import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.HotSpotDiagnosticMXBean.ThreadDumpFormat;
import jdk.jfr.consumer.RecordingStream;
import java.io.*;
import java.lang.foreign.*;
import java.lang.invoke.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 14-16 가상 스레드 심화 — 고정(pinning), JFR, 스레드 덤프.
 *   java --enable-native-access=ALL-UNNAMED PinDemo     → ①~⑤ (①④는 운반 스레드 1개짜리 새 JVM에서)
 */
public class PinDemo {
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    static final Object LOCK = new Object();
    static final ReentrantLock RLOCK = new ReentrantLock();
    static class SlowInit { static { sleep(300); } static void touch() { } }

    // ── 네이티브 코드(C의 qsort)가 자바 비교 함수를 다시 부르게 만들기 (FFM API, 자바 22 정식) ──
    static volatile Runnable inCallback = () -> { };
    static int cmp(MemorySegment x, MemorySegment y) { inCallback.run(); return Integer.compare(x.get(ValueLayout.JAVA_INT, 0), y.get(ValueLayout.JAVA_INT, 0)); }
    static final MethodHandle QSORT;
    static final MemorySegment CMP_STUB;
    static {
        try {
            Linker linker = Linker.nativeLinker();
            QSORT = linker.downcallHandle(linker.defaultLookup().find("qsort").orElseThrow(),
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
            MethodHandle comp = MethodHandles.lookup().findStatic(PinDemo.class, "cmp", MethodType.methodType(int.class, MemorySegment.class, MemorySegment.class));
            CMP_STUB = linker.upcallStub(comp, FunctionDescriptor.of(ValueLayout.JAVA_INT,
                    ValueLayout.ADDRESS.withTargetLayout(ValueLayout.JAVA_INT), ValueLayout.ADDRESS.withTargetLayout(ValueLayout.JAVA_INT)), Arena.global());
        } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
    }
    /** 원소 2개를 qsort — 비교 함수가 정확히 한 번 불리고, 그 안에서 body를 실행 */
    static void viaNative(Runnable body) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment arr = arena.allocateFrom(ValueLayout.JAVA_INT, 2, 1);
            Runnable prev = inCallback;
            inCallback = body;
            try { QSORT.invokeExact(arr, 2L, 4L, CMP_STUB); } catch (Throwable t) { throw new RuntimeException(t); }
            finally { inCallback = prev; }
        }
    }

    public static void main(String[] a) throws Exception {
        if (a.length >= 1 && a[0].equals("pin")) { pinTable(a[1]); return; }
        if (a.length >= 1 && a[0].equals("deadlock")) { deadlock(); return; }
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        child("① 무엇이 운반 스레드를 붙잡나 — 운반 스레드 1개(parallelism=1, maxPoolSize=1)에서 A가 300 ms 막히는 동안 50 ms에 시작한 B가 언제 실행되나", "pin");
        cost();
        jfr();
        child("④ 고정이 만드는 교착 — 운반 스레드 1개에서 A가 네이티브 콜백 안에서 래치를 기다리고, B가 그 래치를 열어 줄 차례", "deadlock");
        dump();
        scheduler();
    }

    // ───────────── ⑥ 스케줄러 들여다보기 (JDK 24+ MXBean) ─────────────
    static void scheduler() throws Exception {
        System.out.println("⑥ jdk.management.VirtualThreadSchedulerMXBean — 기다리는 가상 스레드 1,000개 + 300 ms 동안 계산만 하는 가상 스레드 4개");
        var mx = ManagementFactory.getPlatformMXBean(jdk.management.VirtualThreadSchedulerMXBean.class);
        CountDownLatch release = new CountDownLatch(1);
        long[] firstRun = new long[1];
        long t0 = System.nanoTime();
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 1000; i++) ex.submit(() -> { release.await(); return null; });
            for (int i = 0; i < 4; i++) ex.submit(() -> { long t = System.nanoTime(); while (System.nanoTime() - t < 300_000_000L) Thread.onSpinWait(); return null; });
            Thread.sleep(100);
            ex.submit(() -> { firstRun[0] = System.nanoTime(); return null; });
            System.out.printf("   100 ms 시점: parallelism=%d · poolSize=%d · 올라탄(mounted) %d · 대기열(queued) %d%n",
                    mx.getParallelism(), mx.getPoolSize(), mx.getMountedVirtualThreadCount(), mx.getQueuedVirtualThreadCount());
            release.countDown();
        }
        System.out.printf("   100 ms에 제출한 짧은 가상 스레드가 실제로 실행된 시각: %,d ms (계산하는 가상 스레드가 운반 스레드를 내놓을 때까지)%n", (firstRun[0] - t0) / 1_000_000);
    }

    static void child(String title, String mode) throws Exception {
        System.out.println(title);
        Path fifo = Files.createTempDirectory("pin").resolve("fifo");
        new ProcessBuilder("mkfifo", fifo.toString()).start().waitFor();
        String jbin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process p = new ProcessBuilder(jbin, "--enable-native-access=ALL-UNNAMED", "-Dstdout.encoding=UTF-8",
                "-Djdk.virtualThreadScheduler.parallelism=1", "-Djdk.virtualThreadScheduler.maxPoolSize=1",
                "-cp", System.getProperty("java.class.path"), "PinDemo", mode, fifo.toString()).redirectErrorStream(true).start();
        new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).forEach(l -> System.out.println("   " + l));
        p.waitFor();
    }

    // ───────────── ① 고정 여부 표 ─────────────
    static void pinTable(String fifo) throws Exception {
        viaNative(() -> { });                                     // FFM 준비 비용을 미리 치름
        String[] names = { "Thread.sleep", "synchronized 안에서 sleep", "synchronized 안에서 wait", "ReentrantLock 안에서 sleep",
                           "클래스 초기화(static 블록) 안에서 sleep", "네이티브 콜백 안에서 sleep", "FIFO 파일 read (FileInputStream)" };
        for (int k = 0; k < names.length; k++) {
            final int kind = k;
            long t0 = System.nanoTime();
            if (kind == 6) Thread.ofPlatform().start(() -> { try (var out = new FileOutputStream(fifo)) { sleep(300); out.write(1); } catch (IOException e) { } });
            Thread A = Thread.ofVirtual().start(() -> {
                try {
                    switch (kind) {
                        case 0 -> sleep(300);
                        case 1 -> { synchronized (LOCK) { sleep(300); } }
                        case 2 -> { synchronized (LOCK) { LOCK.wait(300); } }
                        case 3 -> { RLOCK.lock(); try { sleep(300); } finally { RLOCK.unlock(); } }
                        case 4 -> SlowInit.touch();
                        case 5 -> viaNative(() -> sleep(300));
                        default -> { try (var in = new FileInputStream(fifo)) { in.read(); } }
                    }
                } catch (Exception e) { System.out.println(e); }
            });
            Thread.sleep(50);
            long[] bAt = new long[1];
            Thread B = Thread.ofVirtual().start(() -> bAt[0] = System.nanoTime());
            B.join(); A.join();
            long b = (bAt[0] - t0) / 1_000_000;
            System.out.printf("%-38s B 실행 %3d ms → %s%n", names[k], b, b < 120 ? "내려감(고정 아님)" : "고정됨 — 운반 스레드를 붙잡음");
        }
    }

    // ───────────── ② 고정의 대가 ─────────────
    static void cost() throws Exception {
        System.out.println("② 가상 스레드 100개가 각자 50 ms 기다리기 — 기본 스케줄러(운반 스레드 " + Runtime.getRuntime().availableProcessors() + "개)");
        viaNative(() -> { });
        String[] names = { "synchronized 안에서 sleep(50)", "네이티브 콜백 안에서 sleep(50)" };
        for (int kind = 0; kind < 2; kind++) {
            final int k = kind;
            long t0 = System.nanoTime();
            try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < 100; i++) {
                    Object mon = new Object();
                    ex.submit(() -> { if (k == 0) { synchronized (mon) { sleep(50); } } else viaNative(() -> sleep(50)); });
                }
            }
            System.out.printf("   %-34s %,6d ms%n", names[kind], (System.nanoTime() - t0) / 1_000_000);
        }
    }

    // ───────────── ③ JFR로 고정 찾기 ─────────────
    static class SlowInit2 { static { sleep(120); } static void touch() { } }
    static void jfr() throws Exception {
        System.out.println("③ JFR 이벤트 jdk.VirtualThreadPinned (기준 20 ms 이상)");
        List<String> got = Collections.synchronizedList(new ArrayList<>());
        try (RecordingStream rs = new RecordingStream()) {
            rs.enable("jdk.VirtualThreadPinned").withThreshold(Duration.ofMillis(20)).withStackTrace();
            rs.onEvent("jdk.VirtualThreadPinned", e -> got.add(String.format("%d ms · pinnedReason=\"%s\" · blockingOperation=\"%s\"",
                    e.getDuration().toMillis(), e.getString("pinnedReason"), e.getString("blockingOperation"))));
            rs.startAsync();
            Thread.ofVirtual().start(() -> { synchronized (LOCK) { sleep(120); } }).join();
            Thread.ofVirtual().start(SlowInit2::touch).join();
            Thread.ofVirtual().start(() -> viaNative(() -> sleep(120))).join();
            sleep(1500);
        }
        System.out.println("   synchronized 안의 sleep(120)은 이벤트 없음 · 이벤트 " + got.size() + "개:");
        got.forEach(s -> System.out.println("   " + s));
    }

    // ───────────── ④ 고정 + 기다림 = 교착 ─────────────
    static void deadlock() throws Exception {
        viaNative(() -> { });
        CountDownLatch latch = new CountDownLatch(1);
        long t0 = System.nanoTime();
        String[] result = new String[1];
        Thread A = Thread.ofVirtual().start(() -> viaNative(() -> {
            try { result[0] = latch.await(2, TimeUnit.SECONDS) ? "래치 열림" : "2초 시간 초과"; } catch (InterruptedException e) { }
        }));
        Thread.sleep(50);
        long[] bAt = new long[1];
        Thread B = Thread.ofVirtual().start(() -> { bAt[0] = System.nanoTime(); latch.countDown(); });
        A.join(); B.join();
        System.out.printf("A: %s (%,d ms) · B가 실행된 시각 %,d ms — B는 A가 포기한 뒤에야 운반 스레드를 얻었어요%n",
                result[0], (System.nanoTime() - t0) / 1_000_000, (bAt[0] - t0) / 1_000_000);
        CountDownLatch latch2 = new CountDownLatch(1);
        t0 = System.nanoTime();
        Thread A2 = Thread.ofVirtual().start(() -> { try { result[0] = latch2.await(2, TimeUnit.SECONDS) ? "래치 열림" : "2초 시간 초과"; } catch (InterruptedException e) { } });
        Thread.sleep(50);
        Thread B2 = Thread.ofVirtual().start(latch2::countDown);
        A2.join(); B2.join();
        System.out.printf("같은 일을 네이티브 콜백 밖에서: A: %s (%,d ms)%n", result[0], (System.nanoTime() - t0) / 1_000_000);
    }

    // ───────────── ⑤ 스레드 덤프 ─────────────
    static void dump() throws Exception {
        System.out.println("⑤ 기다리는 가상 스레드 1,000개가 있을 때 스레드 덤프");
        CountDownLatch release = new CountDownLatch(1), ready = new CountDownLatch(1000);
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 1000; i++) ex.submit(() -> { ready.countDown(); release.await(); return null; });
            ready.await();
            int classic = ManagementFactory.getThreadMXBean().dumpAllThreads(false, false).length;
            Path f = Files.createTempDirectory("dump").resolve("threads.json");
            ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpThreads(f.toString(), ThreadDumpFormat.JSON);
            String json = Files.readString(f);
            int virt = json.split("\"virtual\": true", -1).length - 1;
            int containers = json.split("\"container\":", -1).length - 1;
            System.out.printf("   ThreadMXBean.dumpAllThreads: %d개 (플랫폼 스레드만)%n", classic);
            System.out.printf("   HotSpotDiagnosticMXBean.dumpThreads(JSON): 파일 %,d KiB · \"virtual\": true %,d개 · 스레드 묶음(container) %d개%n", json.length() / 1024, virt, containers);
            int at = json.indexOf("\"virtual\": true");
            int from = json.lastIndexOf('{', at);
            String one = json.substring(from, Math.min(json.length(), json.indexOf('}', at) + 1)).replaceAll("\\s+", " ");
            System.out.println("   한 항목: " + (one.length() > 260 ? one.substring(0, 260) + " …" : one));
            release.countDown();
        }
    }
}
