import java.io.*;
import java.lang.management.ManagementFactory;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 22-06 논블로킹 서버와 Netty 구조 — 실습 (같은 폴더의 MiniNetty.java를 함께 써요. JDK 22+ 여러 파일 소스 실행)
 *   ① 서버 모델 셋: 연결마다 플랫폼 스레드 / 연결마다 가상 스레드 / 셀렉터 스레드 하나 — 연결 3000개를 붙잡고 스레드·메모리·왕복 시간을 잼(모델마다 자식 JVM)
 *   ② 미니 Netty 파이프라인: 조각나고 붙어서 온 프레임을 디코더가 모으고, 들어오는 길·나가는 길 순서
 *   ③ 이벤트 루프를 막으면: 같은 루프의 다른 연결이 같이 멈춤 → 업무 실행기로 넘기면 해결
 *   ④ 역압: 읽지 않는 상대에게 계속 쓰면 쌓이는 바이트 — 수위표(high/low watermark)로 멈추기
 * 실행: java -Dstdout.encoding=UTF-8 ServerLab.java
 */
public class ServerLab {
    static final InetSocketAddress ANY = new InetSocketAddress("127.0.0.1", 0);

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("model")) { modelChild(args[1], Integer.parseInt(args[2])); return; }
        models();
        pipeline();
        stall();
        backpressure();
    }

    // ① ------------------------------------------------------------------
    static void models() throws Exception {
        System.out.println("① 서버 모델 셋 — 연결 3000개를 열어 둔 채로 (모델마다 새 JVM, 클라이언트는 같은 JVM의 가상 스레드)");
        System.out.println("   모델                     연결 완료   플랫폼 스레드 증가   RSS 증가   3000개 동시 왕복");
        for (String m : List.of("platform", "virtual", "selector")) {
            List<String> cmd = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-Dstdout.encoding=UTF-8", "-Xmx512m", "ServerLab.java", "model", m, "3000"));
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
            pb.environment().remove("JAVA_TOOL_OPTIONS");
            Process p = pb.start();
            System.out.print(new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
            p.waitFor();
        }
    }

    static void modelChild(String model, int n) throws Exception {
        var tm = ManagementFactory.getThreadMXBean();
        System.gc();
        long rss0 = rss();
        int th0 = tm.getThreadCount();
        AtomicInteger accepted = new AtomicInteger();
        int port;
        if (model.equals("selector")) {
            ServerSocketChannel ssc = ServerSocketChannel.open().bind(ANY, 4096);
            ssc.configureBlocking(false);
            Selector sel = Selector.open();
            ssc.register(sel, SelectionKey.OP_ACCEPT);
            port = ssc.socket().getLocalPort();
            Thread.ofPlatform().daemon().name("selector").start(() -> {
                ByteBuffer buf = ByteBuffer.allocate(1024);
                try {
                    while (true) {
                        sel.select();
                        for (Iterator<SelectionKey> it = sel.selectedKeys().iterator(); it.hasNext(); ) {
                            SelectionKey k = it.next(); it.remove();
                            if (k.isAcceptable()) {
                                SocketChannel sc;
                                while ((sc = ssc.accept()) != null) { sc.configureBlocking(false); sc.register(sel, SelectionKey.OP_READ, new StringBuilder()); accepted.incrementAndGet(); }
                            } else if (k.isReadable()) {
                                SocketChannel sc = (SocketChannel) k.channel();
                                buf.clear();
                                int r = sc.read(buf);
                                if (r < 0) { k.cancel(); sc.close(); continue; }
                                StringBuilder sb = (StringBuilder) k.attachment();
                                sb.append(new String(buf.array(), 0, r, StandardCharsets.UTF_8));
                                int nl;
                                while ((nl = sb.indexOf("\n")) >= 0) {
                                    String line = sb.substring(0, nl);
                                    sb.delete(0, nl + 1);
                                    sc.write(ByteBuffer.wrap((line.toUpperCase() + "\n").getBytes(StandardCharsets.UTF_8)));
                                }
                            }
                        }
                    }
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
        } else {
            ServerSocket ss = new ServerSocket(0, 4096, InetAddress.getByName("127.0.0.1"));
            port = ss.getLocalPort();
            Thread.Builder builder = model.equals("platform") ? Thread.ofPlatform().daemon() : Thread.ofVirtual();
            Thread.ofPlatform().daemon().name("acceptor").start(() -> {
                try {
                    while (true) {
                        Socket s = ss.accept();
                        accepted.incrementAndGet();
                        builder.start(() -> {
                            try (s; var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8)); var out = s.getOutputStream()) {
                                String line;
                                while ((line = in.readLine()) != null) out.write((line.toUpperCase() + "\n").getBytes(StandardCharsets.UTF_8));
                            } catch (IOException ignored) { }
                        });
                    }
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
        }
        CountDownLatch connected = new CountDownLatch(n), go = new CountDownLatch(1), done = new CountDownLatch(n), hold = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        long t0 = System.nanoTime();
        InetSocketAddress addr = new InetSocketAddress("127.0.0.1", port);
        for (int i = 0; i < n; i++) {
            Thread.ofVirtual().start(() -> {
                try (SocketChannel c = SocketChannel.open(addr)) {
                    connected.countDown();
                    go.await();
                    c.write(ByteBuffer.wrap("ping\n".getBytes()));
                    ByteBuffer b = ByteBuffer.allocate(16);
                    while (b.position() < 5) c.read(b);
                    if (new String(b.array(), 0, 5).equals("PING\n")) ok.incrementAndGet();
                    done.countDown();
                    hold.await();
                } catch (Exception e) { connected.countDown(); done.countDown(); }
            });
        }
        connected.await();
        while (accepted.get() < n) Thread.sleep(5);
        long tConn = System.nanoTime() - t0;
        Thread.sleep(300);
        System.gc();
        int threads = tm.getThreadCount() - th0;
        long rss = rss() - rss0;
        long t1 = System.nanoTime();
        go.countDown();
        done.await();
        long tRt = System.nanoTime() - t1;
        String label = switch (model) { case "platform" -> "연결마다 플랫폼 스레드"; case "virtual" -> "연결마다 가상 스레드  "; default -> "셀렉터 스레드 하나    "; };
        System.out.printf("   %s    %6.0f ms      %+6d개           %+5d MB    %5.0f ms (정상 %d개)%n", label, tConn / 1e6, threads, rss / 1024, tRt / 1e6, ok.get());
        hold.countDown();
        System.exit(0);
    }

    static long rss() throws IOException {
        for (String l : Files.readAllLines(Path.of("/proc/self/status"))) if (l.startsWith("VmRSS:")) return Long.parseLong(l.replaceAll("\\D", ""));
        return -1;
    }

    // ② ------------------------------------------------------------------
    static void pipeline() throws Exception {
        System.out.println("\n② 미니 Netty 파이프라인 — [프리펜더(out), 디코더(in), 문자열 디코더(in), 문자열 인코더(out), 기록(in/out), 업무(in)]");
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        MiniNetty.Handler trace = new MiniNetty.Handler() {
            public void channelRead(MiniNetty.Ctx ctx, Object msg) { log.add("    in  → 업무 처리기로: \"" + msg + "\" (" + Thread.currentThread().getName() + ")"); ctx.fireRead(msg); }
            public void write(MiniNetty.Ctx ctx, Object msg) { log.add("    out ← 업무 처리기에서: \"" + msg + "\""); ctx.write(msg); }
        };
        MiniNetty.Handler business = new MiniNetty.Handler() {
            public void channelRead(MiniNetty.Ctx ctx, Object msg) { ctx.write("ECHO " + ((String) msg).toUpperCase()); }
        };
        try (MiniNetty.Server server = new MiniNetty.Server(1, () -> List.of(new MiniNetty.LengthFieldPrepender(), new MiniNetty.LengthFieldDecoder(log),
                new MiniNetty.StringDecoder(), new MiniNetty.StringEncoder(), trace, business), 1 << 20, 1 << 19);
             Socket c = new Socket("127.0.0.1", server.port())) {
            c.setTcpNoDelay(true);
            OutputStream out = c.getOutputStream();
            byte[] f1 = frame("안녕"), f2 = frame("hello"), f3 = frame("net");
            for (byte b : f1) { out.write(b); out.flush(); Thread.sleep(20); }       // 첫 프레임은 한 바이트씩
            ByteArrayOutputStream two = new ByteArrayOutputStream();
            two.write(f2); two.write(f3);
            out.write(two.toByteArray()); out.flush();                               // 두 프레임을 한 번에
            DataInputStream in = new DataInputStream(c.getInputStream());
            List<String> replies = new ArrayList<>();
            for (int i = 0; i < 3; i++) { byte[] b = new byte[in.readInt()]; in.readFully(b); replies.add(new String(b, StandardCharsets.UTF_8)); }
            Thread.sleep(50);
            log.forEach(System.out::println);
            System.out.println("  클라이언트가 받은 응답(길이 접두 프레임): " + replies);
        }
    }

    static byte[] frame(String s) {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(4 + b.length).putInt(b.length).put(b).array();
    }

    // ③ ------------------------------------------------------------------
    static void stall() throws Exception {
        System.out.println("\n③ 이벤트 루프를 막으면 — 워커 루프 1개, 연결 A가 \"slow\"(500ms 걸리는 일), 바로 뒤 연결 B가 \"fast\"");
        ExecutorService business = Executors.newVirtualThreadPerTaskExecutor();
        for (boolean offload : new boolean[] { false, true }) {
            MiniNetty.Handler h = new MiniNetty.Handler() {
                public void channelRead(MiniNetty.Ctx ctx, Object msg) {
                    String s = (String) msg;
                    Runnable work = () -> { if (s.equals("slow")) sleep(500); ctx.channel().write("done " + s); };
                    if (offload) business.execute(work); else work.run();
                }
            };
            try (MiniNetty.Server server = new MiniNetty.Server(1, () -> List.of(new MiniNetty.LengthFieldPrepender(), new MiniNetty.LengthFieldDecoder(null),
                    new MiniNetty.StringDecoder(), new MiniNetty.StringEncoder(), h), 1 << 20, 1 << 19);
                 Socket a = new Socket("127.0.0.1", server.port()); Socket b = new Socket("127.0.0.1", server.port())) {
                Thread.sleep(100);
                a.getOutputStream().write(frame("slow"));
                Thread.sleep(20);
                long t0 = System.nanoTime();
                b.getOutputStream().write(frame("fast"));
                DataInputStream bi = new DataInputStream(b.getInputStream());
                byte[] r = new byte[bi.readInt()];
                bi.readFully(r);
                double ms = (System.nanoTime() - t0) / 1e6;
                DataInputStream ai = new DataInputStream(a.getInputStream());
                byte[] ra = new byte[ai.readInt()];
                ai.readFully(ra);
                System.out.printf("  %s → B의 \"%s\" 응답까지 %.1f ms%n", offload ? "업무 실행기로 넘김     " : "루프 스레드에서 직접 처리", new String(r, StandardCharsets.UTF_8), ms);
            }
        }
        business.close();
    }

    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    // ④ ------------------------------------------------------------------
    static void backpressure() throws Exception {
        System.out.println("\n④ 역압 — 상대가 읽지 않는데 서버가 1MB씩 64번 쓰려 할 때 (수위표 높음 2MB / 낮음 1MB)");
        for (boolean respect : new boolean[] { false, true }) {
            AtomicReference<MiniNetty.Channel> chRef = new AtomicReference<>();
            CountDownLatch active = new CountDownLatch(1);
            MiniNetty.Handler h = new MiniNetty.Handler() {
                public void channelActive(MiniNetty.Ctx ctx) { chRef.set(ctx.channel()); active.countDown(); }
            };
            try (MiniNetty.Server server = new MiniNetty.Server(1, () -> List.of(h), 2 << 20, 1 << 20);
                 SocketChannel slow = SocketChannel.open(new InetSocketAddress("127.0.0.1", server.port()))) {
                active.await();
                MiniNetty.Channel ch = chRef.get();
                AtomicInteger produced = new AtomicInteger();
                Thread producer = Thread.ofPlatform().start(() -> {
                    for (int i = 0; i < 64; i++) {
                        if (respect) while (!ch.isWritable()) sleep(5);                       // 쓰기 불가면 멈춤
                        ch.write(ByteBuffer.allocate(1 << 20));
                        produced.incrementAndGet();
                    }
                });
                Thread.sleep(1000);
                long pendingMb = ch.pendingBytes() >> 20;
                System.out.printf("  %s 1초 뒤: 만든 1MB 조각 %d개, 서버 메모리에 쌓인 바이트 %d MB, isWritable=%s%n",
                        respect ? "수위표를 지킴  " : "수위표 무시    ", produced.get(), pendingMb, ch.isWritable());
                ByteBuffer sink = ByteBuffer.allocate(1 << 20);
                long total = 0;
                while (total < 64L << 20) { sink.clear(); int r = slow.read(sink); if (r < 0) break; total += r; }
                producer.join();
                Thread.sleep(100);                                                          // 루프 스레드가 마지막 계산을 마칠 시간
                System.out.printf("    상대가 읽기 시작하자 → 64MB 모두 도착(%d MB), 쌓인 바이트 %d%n", total >> 20, ch.pendingBytes());
            }
        }
    }
}
