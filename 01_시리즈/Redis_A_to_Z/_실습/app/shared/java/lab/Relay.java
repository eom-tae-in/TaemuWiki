package lab;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** 앱과 서버 사이에 끼우는 가짜 길이에요. 지나는 데 걸리는 시간을 늘리거나, 도중에 끊을 수 있어요. */
public final class Relay implements AutoCloseable {
    private record Piece(long due, byte[] bytes) {}
    private final ServerSocket door;
    private final int target;
    private final List<Socket> open = new CopyOnWriteArrayList<>();
    private final AtomicLong replyLeft = new AtomicLong(Long.MAX_VALUE);
    private volatile long oneWayMicros;
    private volatile boolean swallow, refuse;
    public final AtomicLong toServer = new AtomicLong(), toApp = new AtomicLong();

    public Relay(int target, long oneWayMicros) { this(target, oneWayMicros, InetAddress.getLoopbackAddress()); }
    /** 컨테이너가 지나갈 길. 리눅스에서는 도커의 다리 주소에, 맥과 윈도우에서는 이 컴퓨터 안에서만 열어요. */
    public static Relay forContainers(int target, long oneWayMicros) {
        try {
            if (!System.getProperty("os.name").startsWith("Linux")) return new Relay(target, oneWayMicros);
            String bridge = Lab.sh("docker", "network", "inspect", "bridge", "-f", "{{(index .IPAM.Config 0).Gateway}}").strip();
            return new Relay(target, oneWayMicros, InetAddress.getByName(bridge));
        } catch (IOException e) { throw new IllegalStateException(e); }
    }
    private Relay(int target, long oneWayMicros, InetAddress where) {
        this.target = target; this.oneWayMicros = oneWayMicros;
        try { door = new ServerSocket(0, 200, where); }
        catch (IOException e) { throw new IllegalStateException(e); }
        Thread.ofVirtual().start(this::accept);
    }
    public int port() { return door.getLocalPort(); }
    public void delay(long micros) { oneWayMicros = micros; }
    /** 답을 이만큼(바이트)만 돌려보내고 연결을 끊어요. */
    public void cutAfterReply(long bytes) { replyLeft.set(bytes); }
    /** true면 답을 삼켜요. 요청은 서버에 그대로 가요. */
    public void swallowReplies(boolean on) { swallow = on; }
    /** true면 새 연결을 받자마자 끊어요. */
    public void refuse(boolean on) { refuse = on; }
    public void cut() { for (var s : open) shut(s); open.clear(); }

    private void accept() {
        while (!door.isClosed()) {
            try {
                Socket app = door.accept();
                if (refuse) { shut(app); continue; }
                Socket server = new Socket(InetAddress.getLoopbackAddress(), target);
                app.setTcpNoDelay(true); server.setTcpNoDelay(true);
                open.add(app); open.add(server);
                pump(app, server, toServer, false); pump(server, app, toApp, true);
            } catch (IOException ignored) { }
        }
    }
    private void pump(Socket from, Socket to, AtomicLong count, boolean reply) {
        var road = new ArrayBlockingQueue<Piece>(4096);
        Thread.ofVirtual().start(() -> {
            byte[] buf = new byte[65536];
            try {
                for (int n; (n = from.getInputStream().read(buf)) > 0; )
                    road.put(new Piece(System.nanoTime() + oneWayMicros * 1000, java.util.Arrays.copyOf(buf, n)));
            } catch (IOException | InterruptedException ignored) { }
            try { road.put(new Piece(0, null)); } catch (InterruptedException ignored) { }
        });
        Thread.ofPlatform().daemon().start(() -> {
            try {
                for (Piece p; (p = road.take()).bytes() != null; ) {
                    for (long left; (left = p.due() - System.nanoTime()) > 0; ) if (left > 200_000) Thread.sleep(0, (int) Math.min(999_999, left - 100_000)); else Thread.onSpinWait();
                    if (reply && swallow) continue;
                    int n = p.bytes().length;
                    if (reply) {
                        long had = replyLeft.getAndAdd(-n);
                        if (had < n) { to.getOutputStream().write(p.bytes(), 0, (int) Math.max(0, had)); break; }
                    }
                    to.getOutputStream().write(p.bytes()); count.addAndGet(n);
                }
            } catch (IOException | InterruptedException ignored) { }
            shut(from); shut(to);
        });
    }
    private static void shut(Socket s) { try { s.close(); } catch (IOException ignored) { } }
    @Override public void close() { cut(); try { door.close(); } catch (IOException ignored) { } }
}
