import java.lang.classfile.*;
import java.lang.management.*;
import java.lang.ref.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 16-12 finalize의 문제와 Cleaner — finalize가 GC에 주는 부담(등록 비용, GC 두 번, 객체 그래프 붙잡기, 단일 스레드),
 * 부활과 '한 번만', Cleaner의 구조(팬텀 참조, 정리 상태 분리), 람다가 this를 잡는 버그, reachabilityFence가 필요한 이유,
 * Cleaner 스레드, --finalization=disabled, JDK 25에 남은 finalize.
 *   javac -d out FinalizeCleaner.java && java -Dstdout.encoding=UTF-8 -cp out FinalizeCleaner
 */
@SuppressWarnings({ "removal", "deprecation" })
public class FinalizeCleaner {
    static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    static List<String> run(String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(java(), "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path")));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        return out;
    }
    static void show(String title, String... args) throws Exception {
        System.out.println(title);
        for (String l : run(args)) System.out.println("   " + l);
    }
    static volatile Object sink;
    static final MemoryMXBean MEM = ManagementFactory.getMemoryMXBean();
    static long usedMiB() { return MEM.getHeapMemoryUsage().getUsed() >> 20; }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        show("① 작은 객체 200만 개 — 보통 / 빈 finalize / finalize(카운터만 올림) / Cleaner 등록 (-Xmx256m, G1)", "-Xmx256m", "FinalizeCleaner", "cost");
        show("② 16 MiB 배열을 쥔 객체를 버리고 GC — 메모리는 언제 돌아오나 (-Xmx256m)", "-Xmx256m", "FinalizeCleaner", "twogc");
        show("③ 정리가 1 ms 걸리는 객체(64 KiB씩 쥠)를 계속 만들면 (-Xmx64m, 최대 10초)", "-Xmx64m", "FinalizeCleaner", "slow");
        show("④ finalize 하나가 멈추면", "-Xmx256m", "FinalizeCleaner", "block");
        show("⑤ 부활과 '한 번만'", "-Xmx256m", "FinalizeCleaner", "once");
        show("⑤-2 생성자가 실패한 객체도 finalize가 불릴까 — super() 전에 실패 vs 뒤에 실패", "-Xmx256m", "FinalizeCleaner", "ctor");
        show("⑥ Cleaner 정리 동작이 this를 잡으면", "-Xmx256m", "FinalizeCleaner", "lambda");
        show("⑦ 메서드가 아직 실행 중인데 정리가 돌면 — reachabilityFence", "-Xmx256m", "FinalizeCleaner", "fence");
        show("⑧ Cleaner.create()마다 스레드 하나", "-Xmx256m", "FinalizeCleaner", "threads");
        show("⑨ --finalization=disabled", "-Xmx256m", "--finalization=disabled", "FinalizeCleaner", "disabled");
        scan();
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "cost" -> cost();
            case "twogc" -> twoGc();
            case "slow" -> slow();
            case "slow1" -> slowOne(a[1]);
            case "block" -> block();
            case "once" -> once();
            case "lambda" -> lambda();
            case "ctor" -> ctor();
            case "fence" -> fence();
            case "threads" -> threads();
            case "disabled" -> disabled();
            case "scan" -> scan();
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // ---------- ① 등록 비용과 회수 ----------
    static final AtomicLong FINALIZED = new AtomicLong(), CLEANED = new AtomicLong();
    static final Cleaner CLEANER = Cleaner.create();

    static class Plain { long x; }
    static class EmptyFinalize { long x; @Override protected void finalize() { } }
    static class WithFinalize { long x; @Override protected void finalize() { FINALIZED.incrementAndGet(); } }
    static class WithCleaner {
        long x;
        WithCleaner() { CLEANER.register(this, Count.INSTANCE); }
    }
    enum Count implements Runnable { INSTANCE; public void run() { CLEANED.incrementAndGet(); } }

    static long gcCount() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionCount).sum(); }
    static long gcTime() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionTime).sum(); }

    static void cost() throws Exception {
        final int N = 2_000_000;
        Object[] ring = new Object[1024];
        for (int round = 0; round < 2; round++) {          // 0: 워밍업, 1: 측정
            for (String kind : List.of("보통", "빈 finalize", "finalize", "Cleaner")) {
                System.gc(); Thread.sleep(200);
                FINALIZED.set(0); CLEANED.set(0);
                long g0 = gcCount(), t0 = gcTime(), s = System.nanoTime();
                for (int i = 0; i < N; i++) {
                    ring[i & 1023] = switch (kind) { case "보통" -> new Plain(); case "빈 finalize" -> new EmptyFinalize(); case "finalize" -> new WithFinalize(); default -> new WithCleaner(); };
                }
                long alloc = System.nanoTime() - s;
                Arrays.fill(ring, null);
                long w = System.nanoTime();
                long target = kind.equals("finalize") || kind.equals("Cleaner") ? N : 0;
                while ((kind.equals("finalize") ? FINALIZED.get() : CLEANED.get()) < target && System.nanoTime() - w < 30_000_000_000L) {
                    System.gc(); Thread.sleep(20);
                }
                long settle = System.nanoTime() - w;
                if (round == 1)
                    System.out.printf("%-10s 만들기 %6.1f ms (%5.1f ns/개) · 모두 정리될 때까지 %6.0f ms · GC %3d번, GC 시간 %4d ms%n", kind, alloc / 1e6, alloc / (double) N,
                            settle / 1e6, gcCount() - g0, gcTime() - t0);
            }
        }
    }

    // ---------- ② GC 두 번 ----------
    static class BigFinal { byte[] data = new byte[16 << 20]; @Override protected void finalize() { FINALIZED.incrementAndGet(); } }
    static class BigPlain { byte[] data = new byte[16 << 20]; }
    static class BigClean { byte[] data = new byte[16 << 20]; BigClean() { CLEANER.register(this, Count.INSTANCE); } }

    static void twoGc() throws Exception {
        for (String kind : List.of("보통", "finalize", "Cleaner")) {
            System.gc(); Thread.sleep(200);
            FINALIZED.set(0); CLEANED.set(0);
            long base = usedMiB();
            sink = switch (kind) { case "보통" -> new BigPlain(); case "finalize" -> new BigFinal(); default -> new BigClean(); };
            long held = usedMiB() - base;
            sink = null;
            System.gc(); Thread.sleep(300);           // 1번째 GC (그 뒤 정리 스레드가 돌 시간)
            long after1 = usedMiB() - base;
            System.gc(); Thread.sleep(300);           // 2번째 GC
            long after2 = usedMiB() - base;
            System.out.printf("%-8s 쥐고 있을 때 +%d MiB → GC 1번 뒤 +%d MiB → GC 2번 뒤 +%d MiB  (finalize %d번, Cleaner %d번)%n", kind, held, after1, after2, FINALIZED.get(),
                    CLEANED.get());
        }
    }

    // ---------- ③ 느린 정리 ----------
    static class SlowFinal {
        byte[] data = new byte[64 << 10];
        @Override protected void finalize() throws Exception { Thread.sleep(1); FINALIZED.incrementAndGet(); }
    }
    static class SlowClean {
        byte[] data = new byte[64 << 10];
        SlowClean() { CLEANER.register(this, SlowAction.INSTANCE); }
    }
    enum SlowAction implements Runnable {
        INSTANCE;
        public void run() { try { Thread.sleep(1); } catch (InterruptedException e) {} CLEANED.incrementAndGet(); }
    }

    static void slow() throws Exception {
        for (String kind : List.of("finalize", "Cleaner")) {
            List<String> out = run("-Xmx64m", "FinalizeCleaner", "slow1", kind);
            out.forEach(System.out::println);
        }
    }
    static void slowOne(String kind) throws Exception {
        long made = 0, s = System.nanoTime(), lastPrint = s;
        StringBuilder trace = new StringBuilder(4096);
        byte[] reserve = new byte[6 << 20];      // OOM 뒤 출력할 여유
        try {
            while (System.nanoTime() - s < 10_000_000_000L) {
                sink = kind.equals("finalize") ? new SlowFinal() : new SlowClean();
                made++;
                if (System.nanoTime() - lastPrint > 1_000_000_000L) {
                    lastPrint = System.nanoTime();
                    trace.append(String.format(" %ds:%dMiB/%,d", (lastPrint - s) / 1_000_000_000L, usedMiB(),
                            kind.equals("finalize") ? MEM.getObjectPendingFinalizationCount() : made - CLEANED.get()));
                }
            }
            System.out.printf("%-8s 10초 동안 %,d개 만듦 · 정리 %,d개 · OOM 없음 · 초마다(힙/밀린 정리):%s%n", kind, made, kind.equals("finalize") ? FINALIZED.get() : CLEANED.get(), trace);
        } catch (OutOfMemoryError e) {
            sink = null; reserve = null;
            double sec = (System.nanoTime() - s) / 1e9;
            System.out.printf("%-8s %.1f초에 OutOfMemoryError(%s) · 만든 %,d개 · 정리된 %,d개 · 초마다(힙/밀린 정리):%s%n", kind, sec, e.getMessage(), made, kind.equals("finalize") ? FINALIZED.get() : CLEANED.get(), trace);
        }
    }

    // ---------- ④ 멈춘 finalize ----------
    static final CountDownLatch STUCK = new CountDownLatch(1), NEVER = new CountDownLatch(1);
    static class Blocker { @Override protected void finalize() throws Exception { STUCK.countDown(); NEVER.await(); } }

    static void block() throws Exception {
        sink = new Blocker(); sink = null;
        System.gc();
        boolean stuck = STUCK.await(5, TimeUnit.SECONDS);
        Object[] keep = new Object[10_000];
        for (int i = 0; i < keep.length; i++) keep[i] = new WithFinalize();
        keep = null;
        for (int i = 0; i < 5; i++) { System.gc(); Thread.sleep(400); }
        System.out.printf("Blocker의 finalize가 멈춤=%s → 그 뒤 버린 finalize 객체 10,000개 중 2초 동안 finalize된 것 %,d개 · 밀린 개수(getObjectPendingFinalizationCount) %,d%n", stuck,
                FINALIZED.get(), MEM.getObjectPendingFinalizationCount());
        Thread f = Thread.getAllStackTraces().keySet().stream().filter(t -> t.getName().equals("Finalizer")).findFirst().orElseThrow();
        System.out.printf("Finalizer 스레드: 상태 %s · 우선순위 %d · 데몬 %s · 맨 위 스택 %s%n", f.getState(), f.getPriority(), f.isDaemon(),
                Arrays.stream(f.getStackTrace()).filter(e -> e.getClassName().startsWith("FinalizeCleaner")).findFirst().map(Object::toString).orElse("?"));
    }

    // ---------- ⑤ 부활 ----------
    static Revive SAVED;
    static final AtomicInteger REVIVE_CALLS = new AtomicInteger();
    static class Revive { @Override protected void finalize() { REVIVE_CALLS.incrementAndGet(); SAVED = this; } }

    static void once() throws Exception {
        WeakReference<Revive> w = new WeakReference<>(new Revive());
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(200); }
        System.out.printf("1번째로 버림: finalize %d번 · 약한 참조 %s · SAVED %s (부활)%n", REVIVE_CALLS.get(), w.get() == null ? "비워짐" : "남음", SAVED != null ? "있음" : "없음");
        WeakReference<Revive> w2 = new WeakReference<>(SAVED);
        SAVED = null;
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(200); }
        System.out.printf("2번째로 버림: finalize %d번 · 새 약한 참조 %s · SAVED %s (finalize는 다시 안 불리고 그냥 회수)%n", REVIVE_CALLS.get(), w2.get() == null ? "비워짐" : "남음",
                SAVED != null ? "있음" : "없음");
    }

    // ---------- ⑤-2 생성자 실패 ----------
    static final AtomicInteger HALF = new AtomicInteger();
    static class CheckAfter {
        CheckAfter(int v) {
            super();
            if (v < 0) throw new IllegalArgumentException("음수");      // Object 생성자가 끝난 뒤 실패
        }
        @Override protected void finalize() { HALF.incrementAndGet(); }
    }
    static class CheckBefore {
        CheckBefore(int v) {
            if (v < 0) throw new IllegalArgumentException("음수");      // super() 전에 실패 (JDK 25 유연한 생성자 본문)
            super();
        }
        @Override protected void finalize() { HALF.incrementAndGet(); }
    }
    static void ctor() throws Exception {
        for (String kind : List.of("super() 뒤에서 검사", "super() 전에 검사")) {
            HALF.set(0);
            for (int i = 0; i < 1000; i++) {
                try { sink = kind.startsWith("super() 뒤") ? new CheckAfter(-1) : new CheckBefore(-1); } catch (IllegalArgumentException e) { }
            }
            for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(200); }
            System.out.printf("%-14s 생성자가 예외로 실패한 객체 1,000개 → finalize 호출 %,d번%n", kind, HALF.get());
        }
    }

    // ---------- ⑥ 람다가 this를 잡는 버그 ----------
    static class Good {
        final byte[] data = new byte[10 << 10];
        Good() { CLEANER.register(this, Count.INSTANCE); }
    }
    static class Bad {
        final byte[] data = new byte[10 << 10];
        int closed;
        Bad() { CLEANER.register(this, () -> { closed++; CLEANED.incrementAndGet(); }); }   // ← 람다가 this를 잡음
    }

    static void lambda() throws Exception {
        for (String kind : List.of("static 정리 객체", "this를 잡은 람다")) {
            System.gc(); Thread.sleep(200);
            CLEANED.set(0);
            long base = usedMiB();
            Object[] keep = new Object[10_000];
            for (int i = 0; i < keep.length; i++) keep[i] = kind.startsWith("static") ? new Good() : new Bad();
            keep = null;
            for (int i = 0; i < 5; i++) { System.gc(); Thread.sleep(200); }
            System.out.printf("%-12s 10,000개(각 10 KiB) 버리고 GC 5번 → 정리 %,d개 · 힙에 남은 것 +%d MiB%n", kind, CLEANED.get(), usedMiB() - base);
        }
    }

    // ---------- ⑦ reachabilityFence ----------
    static final ConcurrentHashMap<Long, long[]> NATIVE = new ConcurrentHashMap<>();   // '네이티브 자원' 흉내: 핸들 → 메모리
    static final AtomicLong NEXT = new AtomicLong();
    record Free(long h) implements Runnable { public void run() { NATIVE.remove(h); } }

    static class Res {
        final long h;
        Res() { h = NEXT.incrementAndGet(); NATIVE.put(h, new long[16]); CLEANER.register(this, new Free(h)); }
        long work() {
            long hh = h;                    // 이 줄 뒤로 this는 더 안 쓰임
            long s = 0;
            for (int i = 0; i < 2_000_000; i++) {
                long[] mem = NATIVE.get(hh);
                if (mem == null) return -1;    // 해제된 자원을 씀 = use-after-free
                s += mem[i & 15];
            }
            return s;
        }
        long workFenced() {
            try {
                long hh = h;
                long s = 0;
                for (int i = 0; i < 2_000_000; i++) {
                    long[] mem = NATIVE.get(hh);
                    if (mem == null) return -1;
                    s += mem[i & 15];
                }
                return s;
            } finally {
                Reference.reachabilityFence(this);   // 여기까지 this가 살아 있다고 GC에 약속
            }
        }
    }

    static void fence() throws Exception {
        AtomicBoolean stop = new AtomicBoolean();
        Thread gc = new Thread(() -> { while (!stop.get()) { System.gc(); try { Thread.sleep(2); } catch (InterruptedException e) {} } });
        gc.setDaemon(true); gc.start();
        for (boolean f : new boolean[] { false, true }) {
            int bad = 0, n = Integer.getInteger("n", 300);
            for (int i = 0; i < n; i++) if ((f ? new Res().workFenced() : new Res().work()) == -1) bad++;
            System.out.printf("reachabilityFence %-3s: work() %d번 중 실행 도중 자원이 해제된 횟수 %d%n", f ? "있음" : "없음", n, bad);
        }
        stop.set(true);
    }

    // ---------- ⑧ Cleaner 스레드 ----------
    static long cleanerThreads() { return Thread.getAllStackTraces().keySet().stream().filter(t -> t.getName().startsWith("Cleaner-")).count(); }
    static void threads() throws Exception {
        System.out.printf("시작: 'Cleaner-' 스레드 %d개 (이 프로그램의 CLEANER 하나), JDK 내부 공용 Cleaner 스레드 %s%n", cleanerThreads(),
                Thread.getAllStackTraces().keySet().stream().anyMatch(t -> t.getName().equals("Common-Cleaner")) ? "있음(Common-Cleaner)" : "없음");
        List<Cleaner> many = new ArrayList<>();
        for (int i = 0; i < 100; i++) many.add(Cleaner.create());
        Thread.sleep(100);
        System.out.printf("Cleaner.create() 100번 → 'Cleaner-' 스레드 %d개%n", cleanerThreads());
        many = null;
        for (int i = 0; i < 5; i++) { System.gc(); Thread.sleep(200); }
        System.out.printf("Cleaner 100개를 버리고 GC → 'Cleaner-' 스레드 %d개 (Cleaner 자신도 팬텀 참조로 정리되며 스레드가 끝남)%n", cleanerThreads());
    }

    // ---------- ⑨ --finalization=disabled ----------
    static void disabled() throws Exception {
        Object[] keep = new Object[10_000];
        for (int i = 0; i < keep.length; i++) keep[i] = new WithFinalize();
        keep = null;
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(200); }
        boolean finThread = Thread.getAllStackTraces().keySet().stream().anyMatch(t -> t.getName().equals("Finalizer"));
        System.out.printf("finalize 객체 10,000개 버리고 GC → finalize 호출 %,d번 · Finalizer 스레드 %s%n", FINALIZED.get(), finThread ? "있음" : "없음");
    }

    // ---------- ⑩ JDK 25에 남은 finalize ----------
    static void scan() throws Exception {
        System.out.println("⑩ 이 JDK의 모든 모듈에서 finalize()를 직접 선언한 클래스 (클래스 파일을 읽어서)");
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        Map<String, List<String>> byModule = new TreeMap<>();
        int classes = 0;
        try (var mods = Files.list(jrt.getPath("/modules"))) {
            for (Path m : mods.toList()) {
                try (var files = Files.walk(m)) {
                    for (Path f : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                        classes++;
                        ClassModel cm = ClassFile.of().parse(Files.readAllBytes(f));
                        for (MethodModel mm : cm.methods())
                            if (mm.methodName().equalsString("finalize") && mm.methodType().equalsString("()V"))
                                byModule.computeIfAbsent(m.getFileName().toString(), k -> new ArrayList<>()).add(cm.thisClass().asInternalName().replace('/', '.'));
                    }
                }
            }
        }
        System.out.printf("   클래스 %,d개 중 finalize()를 선언한 것 %d개%n", classes, byModule.values().stream().mapToInt(List::size).sum());
        byModule.forEach((m, l) -> System.out.printf("   %-22s %s%n", m, String.join(", ", l)));
    }
}
