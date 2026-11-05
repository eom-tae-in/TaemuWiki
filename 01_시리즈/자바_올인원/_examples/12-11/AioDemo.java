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
 * 12-11 I/O 모델 총정리 실습 ①~⑤ (리눅스 기준)
 * ① 같은 일(200 ms 뒤 도착하는 64바이트 받기)을 다섯 가지 방식으로
 * ② 가상 스레드: 블로킹 코드인데 캐리어는 풀려나는가 (캐리어 1개짜리 JVM을 따로 띄움)
 * ③ AsynchronousFileChannel은 리눅스에서 누가 읽나
 * ④ AsynchronousSocketChannel의 완료 처리는 어느 스레드·어느 코드에서
 * ⑤ 읽기가 끝나기 전에 또 읽으면
 */
public class AioDemo {
    static final int DELAY_MS = 200, MSG = 64;
    static final ThreadMXBean TM = ManagementFactory.getThreadMXBean();

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("vt")) { virtualChild(); return; }
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) fiveModels();
        if (only.isEmpty() || only.contains("2")) virtualThread();
        if (only.isEmpty() || only.contains("3")) asyncFile();
        if (only.isEmpty() || only.contains("4")) asyncSocketThreads();
        if (only.isEmpty() || only.contains("5")) readPending();
    }

    // ── 공통: 연결 한 쌍과 "200 ms 뒤에 보내는" 상대 ────────────────────
    static ServerSocketChannel server;
    static final AtomicLong sentAt = new AtomicLong();

    static SocketChannel peerFor(Object client) throws Exception {
        return server.accept();
    }

    static void sendLater(SocketChannel peer) {
        Thread.ofPlatform().daemon().start(() -> {
            try {
                Thread.sleep(DELAY_MS);
                sentAt.set(System.nanoTime());
                peer.write(ByteBuffer.wrap(new byte[MSG]));
            } catch (Exception e) { throw new RuntimeException(e); }
        });
    }

    static String row(String name, long calls, long longestNs, long cpuNs, String who, long gotAt) {
        return String.format("   %-22s 부른 횟수 %,9d · 가장 오래 걸린 호출 %8.3f ms · 부른 스레드 CPU %6.1f ms · 받은 스레드 %-22s · 도착→받음 %5.0f μs",
                name, calls, longestNs / 1e6, cpuNs / 1e6, who, (gotAt - sentAt.get()) / 1e3);
    }

    // ① 다섯 가지 방식
    static void fiveModels() throws Exception {
        server = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
        SocketAddress addr = server.getLocalAddress();
        System.out.println("① 200 ms 뒤에 도착하는 64바이트를 받기 (호출한 스레드: " + Thread.currentThread().getName() + ")");
        for (int round = 0; round < 2; round++) {          // 첫 바퀴는 데우기, 두 번째 바퀴만 출력
            List<String> out = new ArrayList<>();
            // A. 동기 + 블로킹
            try (SocketChannel c = SocketChannel.open(addr); SocketChannel peer = peerFor(c)) {
                ByteBuffer b = ByteBuffer.allocate(MSG);
                long cpu = TM.getCurrentThreadCpuTime();
                sendLater(peer);
                long s = System.nanoTime();
                c.read(b);
                long got = System.nanoTime();
                out.add(row("A 동기·블로킹 read", 1, got - s, TM.getCurrentThreadCpuTime() - cpu, Thread.currentThread().getName(), got));
            }
            // B. 동기 + 논블로킹 (폴링)
            try (SocketChannel c = SocketChannel.open(addr); SocketChannel peer = peerFor(c)) {
                c.configureBlocking(false);
                ByteBuffer b = ByteBuffer.allocate(MSG);
                long cpu = TM.getCurrentThreadCpuTime(), calls = 0, longest = 0;
                sendLater(peer);
                while (true) {
                    long s = System.nanoTime();
                    int n = c.read(b);
                    longest = Math.max(longest, System.nanoTime() - s);
                    calls++;
                    if (n > 0) break;
                }
                long got = System.nanoTime();
                out.add(row("B 동기·논블로킹 폴링", calls, longest, TM.getCurrentThreadCpuTime() - cpu, Thread.currentThread().getName(), got));
            }
            // C. I/O 멀티플렉싱 (Selector에서 기다리고, 읽기는 직접)
            try (SocketChannel c = SocketChannel.open(addr); SocketChannel peer = peerFor(c); Selector sel = Selector.open()) {
                c.configureBlocking(false);
                c.register(sel, SelectionKey.OP_READ);
                ByteBuffer b = ByteBuffer.allocate(MSG);
                long cpu = TM.getCurrentThreadCpuTime();
                sendLater(peer);
                long s = System.nanoTime();
                sel.select();
                long longest = System.nanoTime() - s;
                c.read(b);
                long got = System.nanoTime();
                out.add(row("C 멀티플렉싱 select+read", 2, longest, TM.getCurrentThreadCpuTime() - cpu, Thread.currentThread().getName(), got));
            }
            // D. 비동기 (CompletionHandler) — 부른 스레드는 그동안 다른 일
            try (AsynchronousSocketChannel ac = AsynchronousSocketChannel.open()) {
                ac.connect(addr).get();
                try (SocketChannel peer = peerFor(ac)) {
                    ByteBuffer b = ByteBuffer.allocate(MSG);
                    CountDownLatch done = new CountDownLatch(1);
                    AtomicLong got = new AtomicLong();
                    AtomicReference<String> who = new AtomicReference<>();
                    long cpu = TM.getCurrentThreadCpuTime();
                    sendLater(peer);
                    long s = System.nanoTime();
                    ac.read(b, null, new CompletionHandler<Integer, Void>() {
                        public void completed(Integer n, Void a) { got.set(System.nanoTime()); who.set(Thread.currentThread().getName()); done.countDown(); }
                        public void failed(Throwable t, Void a) { done.countDown(); }
                    });
                    long longest = System.nanoTime() - s;
                    long otherWork = 0;
                    while (done.getCount() > 0) { Thread.sleep(1); otherWork++; }     // "다른 일" 1 ms씩
                    long cpuUsed = TM.getCurrentThreadCpuTime() - cpu;
                    out.add(row("D 비동기 CompletionHandler", 1, longest, cpuUsed, who.get(), got.get())
                            + String.format("  (기다리는 동안 다른 일 %d번)", otherWork));
                }
            }
            // D'. 비동기 API를 부르고 곧바로 Future.get()
            try (AsynchronousSocketChannel ac = AsynchronousSocketChannel.open()) {
                ac.connect(addr).get();
                try (SocketChannel peer = peerFor(ac)) {
                    ByteBuffer b = ByteBuffer.allocate(MSG);
                    long cpu = TM.getCurrentThreadCpuTime();
                    sendLater(peer);
                    long s = System.nanoTime();
                    Future<Integer> f = ac.read(b);
                    long readCall = System.nanoTime() - s;
                    s = System.nanoTime();
                    f.get();
                    long got = System.nanoTime();
                    out.add(row("D' 비동기 + 바로 get()", 2, Math.max(readCall, got - s), TM.getCurrentThreadCpuTime() - cpu, Thread.currentThread().getName(), got)
                            + String.format("  (read() 자체는 %.3f ms)", readCall / 1e6));
                }
            }
            if (round == 1) out.forEach(System.out::println);
        }
        server.close();
    }

    // ② 가상 스레드: 캐리어 1개짜리 JVM을 따로 띄워요
    static void virtualThread() throws Exception {
        Process p = new ProcessBuilder("java", "-Djdk.virtualThreadScheduler.parallelism=1",
                "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "AioDemo", "vt").redirectErrorStream(true).start();
        new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("Picked")).forEach(System.out::println);
        p.waitFor();
    }

    static void virtualChild() throws Exception {
        server = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
        SocketAddress addr = server.getLocalAddress();
        for (int round = 0; round < 2; round++) {
            AtomicBoolean reading = new AtomicBoolean(true);
            AtomicLong ticks = new AtomicLong(), readMs = new AtomicLong();
            AtomicReference<String> before = new AtomicReference<>(), after = new AtomicReference<>();
            long platformBefore = TM.getThreadCount();
            Thread reader = Thread.ofVirtual().start(() -> {
                try (SocketChannel c = SocketChannel.open(addr); SocketChannel peer = server.accept()) {
                    ByteBuffer b = ByteBuffer.allocate(MSG);
                    sendLater(peer);
                    before.set(Thread.currentThread().toString());
                    long s = System.nanoTime();
                    c.read(b);                                                  // 평범한 블로킹 read
                    readMs.set((System.nanoTime() - s) / 1_000_000);
                    after.set(Thread.currentThread().toString());
                } catch (Exception e) { throw new RuntimeException(e); }
                finally { reading.set(false); }
            });
            Thread other = Thread.ofVirtual().start(() -> {                     // 같은 캐리어를 나눠 쓰는 다른 가상 스레드
                while (reading.get()) {
                    ticks.incrementAndGet();
                    try { Thread.sleep(1); } catch (InterruptedException e) { return; }
                }
            });
            reader.join(); other.join();
            if (round == 1) {
                System.out.printf("② 캐리어 1개인 JVM: 가상 스레드의 블로킹 read가 %d ms 동안 기다리는 사이, 다른 가상 스레드가 1 ms 일을 %d번 했어요%n", readMs.get(), ticks.get());
                System.out.println("   read 전: " + before.get());
                System.out.println("   read 뒤: " + after.get());
                System.out.println("   플랫폼 스레드 수 " + platformBefore + " → " + TM.getThreadCount() + " (가상 스레드는 세지 않아요)");
            }
        }
        fifoRead();
    }

    // ②-2 같은 일을 "파일"(이름 있는 파이프)에서: 파일은 epoll에 못 올리니 캐리어를 붙잡아요
    static void fifoRead() throws Exception {
        Path fifo = Path.of("data", "pipe");
        Files.createDirectories(fifo.getParent());
        Files.deleteIfExists(fifo);
        new ProcessBuilder("mkfifo", fifo.toString()).start().waitFor();
        AtomicBoolean reading = new AtomicBoolean(true);
        AtomicLong ticks = new AtomicLong(), readMs = new AtomicLong();
        Thread.ofPlatform().daemon().start(() -> {                              // 200 ms 뒤에 쓰는 쪽
            try { Thread.sleep(DELAY_MS); try (var out = new java.io.FileOutputStream(fifo.toFile())) { out.write(new byte[MSG]); } }
            catch (Exception e) { throw new RuntimeException(e); }
        });
        Thread other = Thread.ofVirtual().start(() -> {
            while (reading.get()) {
                ticks.incrementAndGet();
                try { Thread.sleep(1); } catch (InterruptedException e) { return; }
            }
        });
        Thread.sleep(20);                                                      // other가 먼저 돌기 시작하게
        long ticksBefore = ticks.get();
        Thread reader = Thread.ofVirtual().start(() -> {
            long s = System.nanoTime();
            try (var in = new java.io.FileInputStream(fifo.toFile())) { in.readNBytes(MSG); }   // 여는 것도, 읽는 것도 블로킹
            catch (Exception e) { throw new RuntimeException(e); }
            readMs.set((System.nanoTime() - s) / 1_000_000);
            reading.set(false);
        });
        reader.join(); other.join();
        System.out.printf("   같은 일을 이름 있는 파이프(FileInputStream)로: %d ms 기다리는 사이 다른 가상 스레드는 %d번 (소켓일 때와 비교해 보세요)%n",
                readMs.get(), ticks.get() - ticksBefore);
        Files.deleteIfExists(fifo);
    }

    // ③ AsynchronousFileChannel — 리눅스에서는 누가 읽나
    static void asyncFile() throws Exception {
        Path dir = Files.createDirectories(Path.of("data"));
        Path f = dir.resolve("64m.bin");
        if (!Files.exists(f) || Files.size(f) != (64 << 20)) {
            try (FileChannel ch = FileChannel.open(f, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer b = ByteBuffer.allocate(1 << 20);
                for (int i = 0; i < 64; i++) { b.clear(); ch.write(b); }
            }
        }
        int reads = 2000;
        Set<String> threads = ConcurrentHashMap.newKeySet();
        AtomicReference<List<String>> frames = new AtomicReference<>();
        AtomicReference<String> threadClass = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(reads);
        long platformBefore = TM.getThreadCount();
        TM.resetPeakThreadCount();
        long s = System.nanoTime(), callNs = 0;
        try (AsynchronousFileChannel ch = AsynchronousFileChannel.open(f, StandardOpenOption.READ)) {
            for (int i = 0; i < reads; i++) {
                ByteBuffer b = ByteBuffer.allocate(4096);
                long cs = System.nanoTime();
                ch.read(b, (long) i * 32768, null, new CompletionHandler<Integer, Void>() {
                    public void completed(Integer n, Void a) {
                        threads.add(Thread.currentThread().getName());
                        if (frames.get() == null) {
                            threadClass.set(Thread.currentThread().getClass().getName());
                            frames.compareAndSet(null, StackWalker.getInstance().walk(st -> st
                                    .map(fr -> fr.getClassName().replaceFirst("^.*\\.", "") + "." + fr.getMethodName())
                                    .skip(1).limit(4).toList()));
                        }
                        done.countDown();
                    }
                    public void failed(Throwable t, Void a) { done.countDown(); }
                });
                callNs += System.nanoTime() - cs;
            }
            done.await();
        }
        long ms = (System.nanoTime() - s) / 1_000_000;
        System.out.printf("③ AsynchronousFileChannel로 4 KiB 읽기 %,d번 (%d ms, read() 호출 평균 %.1f μs): 완료 처리기를 부른 스레드 %d개 %s%n",
                reads, ms, callNs / 1e3 / reads, threads.size(), new TreeSet<>(threads).stream().limit(3).toList());
        System.out.println("   스레드 클래스 " + threadClass.get() + " · 플랫폼 스레드 " + platformBefore + " → 최대 " + TM.getPeakThreadCount());
        System.out.println("   처리기 아래 스택: " + String.join(" ← ", frames.get()));
    }

    // ④ AsynchronousSocketChannel — 완료 처리는 누가, 어디서
    static void asyncSocketThreads() throws Exception {
        try (ServerSocketChannel ss = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
             AsynchronousSocketChannel ac = AsynchronousSocketChannel.open()) {
            ac.connect(ss.getLocalAddress()).get();
            try (SocketChannel peer = ss.accept()) {
                for (int k = 0; k < 2; k++) {
                    boolean already = k == 0;
                    if (already) { peer.write(ByteBuffer.wrap(new byte[MSG])); Thread.sleep(50); }   // 데이터가 이미 와 있음
                    else { server = ss; sendLater(peer); }                                         // 나중에 옴
                    CompletableFuture<String> where = new CompletableFuture<>();
                    ac.read(ByteBuffer.allocate(MSG), null, new CompletionHandler<Integer, Void>() {
                        public void completed(Integer n, Void a) {
                            List<String> fr = StackWalker.getInstance().walk(st -> st
                                    .map(x -> x.getClassName().replaceFirst("^.*\\.", "") + "." + x.getMethodName())
                                    .filter(x -> !x.startsWith("AioDemo")).limit(7).toList());
                            where.complete(Thread.currentThread().getName() + " · " + String.join(" ← ", fr));
                        }
                        public void failed(Throwable t, Void a) { where.complete("실패 " + t); }
                    });
                    System.out.println((k == 0 ? "④ 데이터가 이미 와 있을 때  " : "   데이터가 나중에 올 때    ") + "처리기: " + where.get(2, TimeUnit.SECONDS));
                }
            }
        }
    }

    // ⑤ 읽기가 끝나기 전에 또 읽으면
    static void readPending() throws Exception {
        try (ServerSocketChannel ss = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
             AsynchronousSocketChannel ac = AsynchronousSocketChannel.open()) {
            ac.connect(ss.getLocalAddress()).get();
            try (SocketChannel peer = ss.accept()) {
                ac.read(ByteBuffer.allocate(MSG));                               // 아직 아무것도 안 옴 → 진행 중
                try {
                    ac.read(ByteBuffer.allocate(MSG));
                    System.out.println("⑤ 두 번째 read 성공?!");
                } catch (ReadPendingException e) {
                    System.out.println("⑤ 첫 read가 진행 중일 때 두 번째 read → " + e.getClass().getSimpleName() + " (쓰기는 따로라 write는 돼요: "
                            + ac.write(ByteBuffer.wrap(new byte[]{1})).get() + "바이트)");
                }
            }
        }
    }
}
