import java.io.*;
import java.lang.management.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 12-10 논블로킹 I/O와 Selector 실습 ①~⑥ (리눅스 기준, ②는 RSS를 /proc/self/status로 재요)
 */
public class NioDemo {
    static final int MSG = 64;

    public static void main(String[] args) throws Exception {
        if (args.length > 1 && args[0].equals("serve")) { serveOnly(args[1]); return; }
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) nonBlockingSemantics();
        if (only.isEmpty() || only.contains("2")) thousandClients();
        if (only.isEmpty() || only.contains("3")) forgotRemove();
        if (only.isEmpty() || only.contains("4")) opWriteBusy();
        if (only.isEmpty() || only.contains("5")) wakeup();
        if (only.isEmpty() || only.contains("6")) blockedLoop();
    }

    // ① 논블로킹 채널: 데이터가 없으면 read는 0, 보낼 자리가 없으면 write는 0
    static void nonBlockingSemantics() throws Exception {
        try (ServerSocketChannel server = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
             SocketChannel client = SocketChannel.open(server.getLocalAddress());
             SocketChannel peer = server.accept()) {                     // peer는 아무것도 보내지도, 읽지도 않음
            client.configureBlocking(false);
            ByteBuffer b = ByteBuffer.allocate(1024);
            int r = client.read(b);
            long t = System.nanoTime();
            for (int i = 0; i < 10_000; i++) client.read(b);                  // 데워진 뒤 1만 번 평균
            long readNs = (System.nanoTime() - t) / 10_000;
            ByteBuffer big = ByteBuffer.allocateDirect(64 << 10);
            long total = 0;
            int calls = 0, partial = 0;
            while (true) {
                big.clear();
                int w = client.write(big);
                calls++;
                if (w == 0) break;
                if (w < big.capacity()) partial++;
                total += w;
            }
            System.out.printf("① 상대가 아무것도 안 보낼 때 논블로킹 read → %d (%.1f μs 만에 돌아옴)%n", r, readNs / 1e3);
            System.out.printf("   상대가 안 읽을 때 64 KiB씩 논블로킹 write → %,d바이트까지 들어가고(호출 %d번, 일부만 쓴 호출 %d번) 그다음 write → 0%n", total, calls, partial);
            client.configureBlocking(true);
            ExecutorService ex = Executors.newSingleThreadExecutor();
            Future<Integer> f = ex.submit(() -> client.read(ByteBuffer.allocate(16)));
            String blocking;
            try { f.get(500, TimeUnit.MILLISECONDS); blocking = "돌아옴"; } catch (TimeoutException e) { blocking = "0.5초 동안 돌아오지 않음(블로킹)"; }
            System.out.println("   같은 채널을 블로킹으로 바꾸고 read → " + blocking);
            ex.shutdownNow();
        }
    }

    // ── 세 가지 에코 서버 ───────────────────────────────────────────────
    interface Server extends Closeable { int port(); }

    /** Selector 하나 + 스레드 하나 */
    static Server nioServer() throws IOException {
        Selector sel = Selector.open();
        ServerSocketChannel ssc = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0), 2048);
        ssc.configureBlocking(false);
        ssc.register(sel, SelectionKey.OP_ACCEPT);
        AtomicBoolean stop = new AtomicBoolean();
        Thread loop = new Thread(() -> {
            try {
                while (!stop.get()) {
                    sel.select();
                    Iterator<SelectionKey> it = sel.selectedKeys().iterator();
                    while (it.hasNext()) {
                        SelectionKey k = it.next();
                        it.remove();                                           // ★ 처리한 키는 지워야 해요
                        if (!k.isValid()) continue;
                        if (k.isAcceptable()) {
                            SocketChannel c = ((ServerSocketChannel) k.channel()).accept();
                            if (c == null) continue;
                            c.configureBlocking(false);
                            c.register(sel, SelectionKey.OP_READ, ByteBuffer.allocate(4096));
                        } else if (k.isReadable() || k.isWritable()) {
                            SocketChannel c = (SocketChannel) k.channel();
                            ByteBuffer buf = (ByteBuffer) k.attachment();
                            if (k.isReadable() && c.read(buf) == -1) { k.cancel(); c.close(); continue; }
                            buf.flip();
                            c.write(buf);                                      // 에코
                            buf.compact();
                            k.interestOps(buf.position() > 0 ? SelectionKey.OP_WRITE : SelectionKey.OP_READ);
                        }
                    }
                }
            } catch (IOException | ClosedSelectorException e) { }
        }, "nio-event-loop");
        loop.start();
        return new Server() {
            public int port() { return ssc.socket().getLocalPort(); }
            public void close() throws IOException { stop.set(true); sel.wakeup(); try { loop.join(); } catch (InterruptedException e) { } for (SelectionKey k : sel.keys()) k.channel().close(); sel.close(); }
        };
    }

    /** 연결마다 스레드 하나(블로킹) — 플랫폼 스레드 또는 가상 스레드 */
    static Server blockingServer(boolean virtual) throws IOException {
        ServerSocket ss = new ServerSocket(0, 2048, InetAddress.getByName("127.0.0.1"));
        Thread.Builder builder = virtual ? Thread.ofVirtual() : Thread.ofPlatform();
        Thread acceptor = builder.start(() -> {
            while (!ss.isClosed()) {
                try {
                    Socket s = ss.accept();
                    builder.start(() -> {
                        try (s; InputStream in = s.getInputStream(); OutputStream out = s.getOutputStream()) {
                            byte[] b = new byte[4096]; int n;
                            while ((n = in.read(b)) != -1) out.write(b, 0, n);
                        } catch (IOException e) { }
                    });
                } catch (IOException e) { return; }
            }
        });
        return new Server() {
            public int port() { return ss.getLocalPort(); }
            public void close() throws IOException { ss.close(); }
        };
    }

    static long rssMiB() throws IOException {
        for (String l : Files.readAllLines(Path.of("/proc/self/status")))
            if (l.startsWith("VmRSS:")) return Long.parseLong(l.replaceAll("\\D+", "")) >> 10;
        return -1;
    }

    /** 가상 스레드 클라이언트 n개가 모두 연결한 뒤 64바이트를 rounds번 주고받아요 */
    static long[] drive(int port, int n, int rounds) throws Exception {
        CountDownLatch connected = new CountDownLatch(n), go = new CountDownLatch(1), done = new CountDownLatch(n);
        AtomicInteger ok = new AtomicInteger();
        List<Socket> sockets = Collections.synchronizedList(new ArrayList<>());
        byte[] msg = new byte[MSG];
        Arrays.fill(msg, (byte) 'x');
        for (int i = 0; i < n; i++) {
            Thread.ofVirtual().start(() -> {
                try (Socket s = new Socket("127.0.0.1", port)) {
                    sockets.add(s);
                    connected.countDown();
                    go.await();
                    InputStream in = s.getInputStream(); OutputStream out = s.getOutputStream();
                    byte[] back = new byte[MSG];
                    for (int r = 0; r < rounds; r++) { out.write(msg); in.readNBytes(back, 0, MSG); }
                    if (Arrays.equals(back, msg)) ok.incrementAndGet();
                    done.countDown();
                    done.await();                                           // 모두 끝날 때까지 연결 유지
                } catch (Exception e) { connected.countDown(); done.countDown(); }
            });
        }
        connected.await();
        Thread.sleep(300);                                                  // 서버가 연결을 다 받을 시간
        ThreadMXBean tm = ManagementFactory.getThreadMXBean();
        long threadsWhileConnected = tm.getThreadCount(), rss = rssMiB();
        long t = System.nanoTime();
        go.countDown();
        done.await();
        long ms = (System.nanoTime() - t) / 1_000_000;
        return new long[]{ok.get(), ms, threadsWhileConnected, rss};
    }

    // ② 동시 연결 1,000개를 세 방식의 서버로
    static void thousandClients() throws Exception {
        String[] names = {"Selector 스레드 1개", "연결마다 플랫폼 스레드", "연결마다 가상 스레드"};
        System.out.println("② 동시 연결 1,000개가 64바이트를 20번씩 주고받기 (각 방식은 따로 띄운 JVM에서):");
        for (int k = 0; k < 3; k++) {
            Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "NioDemo", "serve", String.valueOf(k))
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("Picked")).findFirst().orElse("");
            p.waitFor();
            System.out.printf("   %-22s %s%n", names[k], out);
        }
    }

    static void serveOnly(String kind) throws Exception {
        int k = Integer.parseInt(kind);
        ThreadMXBean tm = ManagementFactory.getThreadMXBean();
        long base = tm.getThreadCount(), rss0 = rssMiB();
        try (Server s = k == 0 ? nioServer() : blockingServer(k == 2)) {
            long[] r = drive(s.port(), 1000, 20);
            System.out.printf("성공 %d/1000 · %d ms · 연결된 동안 JVM 스레드 %d개(시작 %d) · RSS %d → %d MiB%n", r[0], r[1], r[2], base, rss0, r[3]);
        }
    }

    // ③ selectedKeys에서 지우지 않으면
    static void forgotRemove() throws Exception {
        try (Selector sel = Selector.open(); ServerSocketChannel ssc = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0))) {
            ssc.configureBlocking(false);
            ssc.register(sel, SelectionKey.OP_ACCEPT);
            SocketChannel one = SocketChannel.open(ssc.getLocalAddress());
            int loops = 0, acceptedReal = 0, acceptedNull = 0, selectZero = 0;
            while (loops++ < 5) {
                int n = sel.selectNow();
                if (n == 0) selectZero++;
                for (SelectionKey k : sel.selectedKeys()) {                  // 버그: 처리한 키를 지우지 않음
                    if (k.isAcceptable()) {
                        SocketChannel c = ssc.accept();
                        if (c == null) acceptedNull++; else { acceptedReal++; c.close(); }
                    }
                }
                Thread.sleep(10);
            }
            System.out.println("③ 연결 1개, 처리한 키를 지우지 않은 루프 5바퀴: select가 0을 돌려준 바퀴 " + selectZero + " · 그런데도 accept를 부른 횟수 "
                    + (acceptedReal + acceptedNull) + " (진짜 연결 " + acceptedReal + ", null " + acceptedNull + ") · selectedKeys에 남은 키 " + sel.selectedKeys().size());
            one.close();
        }
    }

    // ④ OP_WRITE를 늘 켜 두면 — 소켓은 거의 늘 "쓸 수 있음"
    static void opWriteBusy() throws Exception {
        try (ServerSocketChannel ssc = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
             SocketChannel c = SocketChannel.open(ssc.getLocalAddress());
             SocketChannel peer = ssc.accept();
             Selector sel = Selector.open()) {
            c.configureBlocking(false);
            long[] counts = new long[2];
            for (int mode = 0; mode < 2; mode++) {
                SelectionKey key = c.register(sel, mode == 0 ? SelectionKey.OP_READ : SelectionKey.OP_READ | SelectionKey.OP_WRITE);
                long end = System.nanoTime() + 200_000_000L, wakeups = 0;
                while (System.nanoTime() < end) {
                    if (sel.select(50) > 0) wakeups++;
                    sel.selectedKeys().clear();
                }
                counts[mode] = wakeups;
                key.cancel();
                sel.selectNow();
            }
            System.out.printf("④ 보낼 게 없는 소켓, 0.2초 동안 select가 깨어난 횟수: OP_READ만 %,d번 · OP_WRITE도 켜 둠 %,d번 (CPU를 헛돌림)%n", counts[0], counts[1]);
        }
    }

    // ⑤ select()에서 잠든 스레드 깨우기
    static void wakeup() throws Exception {
        try (Selector sel = Selector.open()) {
            long[] returned = new long[1];
            int[] n = new int[1];
            Thread t = new Thread(() -> {
                try { n[0] = sel.select(); } catch (IOException e) { }
                returned[0] = System.nanoTime();
            });
            t.start();
            Thread.sleep(300);
            String state = t.getState().toString();
            long w = System.nanoTime();
            sel.wakeup();
            t.join();
            System.out.printf("⑤ 등록된 채널 없이 select() → 300 ms 뒤 상태 %s · wakeup() 뒤 %.2f ms 만에 %d을 돌려주고 깨어남%n", state, (returned[0] - w) / 1e6, n[0]);
        }
    }

    // ⑥ 이벤트 루프에서 오래 걸리는 일을 하면 — 모두가 기다려요
    static void blockedLoop() throws Exception {
        for (int slow = 0; slow < 2; slow++) {
            Selector sel = Selector.open();
            ServerSocketChannel ssc = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
            ssc.configureBlocking(false);
            ssc.register(sel, SelectionKey.OP_ACCEPT);
            boolean blockOnSlow = slow == 1;
            Thread loop = new Thread(() -> {
                try {
                    while (sel.isOpen()) {
                        sel.select();
                        Iterator<SelectionKey> it = sel.selectedKeys().iterator();
                        while (it.hasNext()) {
                            SelectionKey k = it.next(); it.remove();
                            if (k.isAcceptable()) { SocketChannel c = ssc.accept(); if (c != null) { c.configureBlocking(false); c.register(sel, SelectionKey.OP_READ); } }
                            else if (k.isReadable()) {
                                SocketChannel c = (SocketChannel) k.channel();
                                ByteBuffer b = ByteBuffer.allocate(1);
                                if (c.read(b) == -1) { k.cancel(); c.close(); continue; }
                                if (blockOnSlow && b.get(0) == 'S') Thread.sleep(300);   // "느린 요청"을 루프 안에서 처리
                                b.flip(); c.write(b);
                            }
                        }
                    }
                } catch (Exception e) { }
            });
            loop.start();
            int port = ssc.socket().getLocalPort();
            try (Socket slowC = new Socket("127.0.0.1", port); Socket fast = new Socket("127.0.0.1", port)) {
                Thread.sleep(50);
                slowC.getOutputStream().write('S');                          // 느린 요청 먼저
                Thread.sleep(10);
                long t = System.nanoTime();
                fast.getOutputStream().write('f');
                fast.getInputStream().read();
                long ms = (System.nanoTime() - t) / 1_000_000;
                slowC.getInputStream().read();
                System.out.printf("⑥ %s: 빠른 요청의 응답 시간 %d ms%n", blockOnSlow ? "느린 요청을 이벤트 루프에서 300 ms 처리" : "모든 요청이 빠를 때      ", ms);
            }
            sel.close(); ssc.close(); loop.join(1000);
        }
    }
}
