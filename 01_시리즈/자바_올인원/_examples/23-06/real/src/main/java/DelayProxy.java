import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

/** 먼 네트워크 흉내: 받은 바이트를 정해진 시간 뒤에 넘겨주고, 방향이 "서버 → 클라이언트"로 바뀐 횟수(왕복)를 세요. */
final class DelayProxy implements AutoCloseable {
    final ServerSocket server;
    final AtomicInteger roundTrips = new AtomicInteger();
    volatile boolean clientSpokeLast;

    DelayProxy(int target, long delayNanos) throws IOException {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        daemon(() -> {
            while (!server.isClosed()) {
                Socket client = server.accept(), upstream = new Socket(InetAddress.getLoopbackAddress(), target);
                client.setTcpNoDelay(true);
                upstream.setTcpNoDelay(true);
                pipe(client, upstream, delayNanos, true);
                pipe(upstream, client, delayNanos, false);
            }
        });
    }

    int port() { return server.getLocalPort(); }

    void pipe(Socket from, Socket to, long delayNanos, boolean fromClient) {
        record Chunk(long due, byte[] data) {}
        BlockingQueue<Chunk> q = new LinkedBlockingQueue<>();
        daemon(() -> {
            byte[] buf = new byte[64 * 1024];
            try (InputStream in = from.getInputStream()) {
                for (int n; (n = in.read(buf)) > 0; ) {
                    if (fromClient) clientSpokeLast = true;
                    else if (clientSpokeLast) { clientSpokeLast = false; roundTrips.incrementAndGet(); }
                    q.put(new Chunk(System.nanoTime() + delayNanos, Arrays.copyOf(buf, n)));
                }
            } catch (IOException ignored) { }
            q.put(new Chunk(0, null));
        });
        daemon(() -> {
            try (OutputStream out = to.getOutputStream()) {
                for (Chunk c; (c = q.take()).data() != null; ) {
                    long wait = c.due() - System.nanoTime();
                    if (wait > 0) LockSupport.parkNanos(wait);
                    out.write(c.data());
                    out.flush();
                }
            } catch (IOException ignored) { }
            try { from.close(); to.close(); } catch (IOException ignored) { }
        });
    }

    interface Job { void run() throws Exception; }
    static void daemon(Job j) { Thread.ofPlatform().daemon().start(() -> { try { j.run(); } catch (Exception ignored) { } }); }

    @Override public void close() throws IOException { server.close(); }
}
