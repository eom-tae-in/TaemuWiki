import java.lang.management.*;
import java.lang.ref.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import javax.management.*;

/**
 * 16-13 자바 메모리 누수 패턴 — '바닥이 올라가는 톱니', static 컬렉션, equals 없는 키·변하는 키, 해제 안 한 리스너와
 * 약한 리스너의 함정, 내부 클래스·람다의 캡처, 다 쓴 칸을 붙잡는 자료구조, 줄지 않는 용량, 무한 큐, 히스토그램 비교로 찾기.
 *   javac -d out LeakDemo.java && java -Dstdout.encoding=UTF-8 -cp out LeakDemo
 */
public class LeakDemo {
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
    static long used() { return MEM.getHeapMemoryUsage().getUsed(); }
    static long floorMiB() throws InterruptedException { for (int i = 0; i < 2; i++) { System.gc(); Thread.sleep(50); } return used() >> 20; }
    static long gcCount() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionCount).sum(); }
    static long gcTime() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionTime).sum(); }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a); return; }
        show("① 요청마다 100 KiB를 쓰고 버리는 서버 — 그중 1 KiB를 static 리스트에 남기면 (-Xmx128m, G1)", "-Xmx128m", "-Xlog:disable", "LeakDemo", "floor");
        show("② 키 — equals·hashCode가 없는 키, 넣은 뒤 바뀐 키", "-Xmx256m", "LeakDemo", "keys");
        show("③ 리스너 — 화면 1,000개(각 100 KiB)가 이벤트 버스에 등록하고 닫힘", "-Xmx512m", "LeakDemo", "listener");
        show("④ 캡처 — 오래 사는 목록에 넘긴 콜백이 1000 KiB짜리 바깥 객체를 붙잡나", "-Xmx512m", "LeakDemo", "capture");
        show("⑤ 다 쓴 칸 — 배열로 만든 스택에 1000 KiB 배열 100개를 넣었다 모두 꺼내면", "-Xmx512m", "LeakDemo", "stack");
        show("⑥ 줄지 않는 용량 — 1,000만 개 넣었다 비운 ArrayList·HashMap", "-Xmx1g", "LeakDemo", "capacity");
        show("⑦ 무한 큐 — 처리보다 빨리 들어오는 작업(각 10 KiB) (-Xmx64m, 5초)", "-Xmx64m", "LeakDemo", "queue");
        show("⑧ 찾기 — 클래스 히스토그램을 두 번 떠서 비교", "-Xmx512m", "LeakDemo", "histo");
    }

    static void child(String[] a) throws Exception {
        switch (a[0]) {
            case "floor" -> floor();
            case "floor1" -> floorOne(a[1].equals("leak"));
            case "keys" -> keys();
            case "listener" -> listener();
            case "capture" -> capture();
            case "stack" -> stack();
            case "capacity" -> capacity();
            case "queue" -> queue();
            case "queue1" -> queueOne(a[1].equals("bounded"));
            case "histo" -> histo();
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    // ---------- ① 바닥이 올라가는 톱니 ----------
    static final List<byte[]> AUDIT = new ArrayList<>();      // "나중에 보려고" 모아 두는 static 리스트

    static void floor() throws Exception {
        for (String kind : List.of("ok", "leak")) for (String l : run("-Xmx128m", "-Xlog:disable", "LeakDemo", "floor1", kind)) System.out.println(l);
    }
    static void floorOne(boolean leak) throws Exception {
        StringBuilder trace = new StringBuilder(8192);
        byte[] reserve = new byte[4 << 20];
        long s = System.nanoTime(), req = 0;
        long lastG = gcCount(), lastT = gcTime(), lastS = s;
        try {
            for (req = 1; req <= 200_000; req++) {
                sink = new byte[100 << 10];                      // 요청 처리 중 쓰고 버리는 메모리
                if (leak) AUDIT.add(new byte[1 << 10]);          // 1 KiB만 남김
                if (req % 20_000 == 0) {
                    long now = System.nanoTime(), g = gcCount(), t = gcTime();
                    double share = (t - lastT) / ((now - lastS) / 1e6) * 100;
                    long f = floorMiB();
                    trace.append(String.format("%n      요청 %,7d: 바닥 %3d MiB · 그사이 GC %4d번 · GC 시간 비율 %4.1f%%", req, f, g - lastG, share));
                    lastG = gcCount(); lastT = gcTime(); lastS = System.nanoTime();
                }
            }
            System.out.printf("%s 20만 요청 완료 · %.1f초%s%n", leak ? "누수 있음" : "누수 없음", (System.nanoTime() - s) / 1e9, trace);
        } catch (OutOfMemoryError e) {
            reserve = null; sink = null;
            long n = AUDIT.size();
            AUDIT.clear();
            System.out.printf("%s 요청 %,d번째에 OutOfMemoryError(%s) · %.1f초 · AUDIT %,d개(%d MiB)%s%n", leak ? "누수 있음" : "누수 없음", req, e.getMessage(),
                    (System.nanoTime() - s) / 1e9, n, n >> 10, trace);
        }
    }

    // ---------- ② 키 ----------
    static final class NoEqualsKey { final int id; NoEqualsKey(int id) { this.id = id; } }
    record GoodKey(int id) {}
    static final class MutableKey {
        int id;
        MutableKey(int id) { this.id = id; }
        @Override public boolean equals(Object o) { return o instanceof MutableKey k && k.id == id; }
        @Override public int hashCode() { return Integer.hashCode(id); }
    }

    static void keys() {
        Map<Object, String> m1 = new HashMap<>(), m2 = new HashMap<>();
        for (int i = 0; i < 100_000; i++) {
            m1.put(new NoEqualsKey(i % 100), "v");
            m2.put(new GoodKey(i % 100), "v");
        }
        System.out.printf("같은 id 100종류로 put 10만 번 → equals 없는 키 맵 크기 %,d · record 키 맵 크기 %,d%n", m1.size(), m2.size());
        Map<MutableKey, String> m3 = new HashMap<>();
        List<MutableKey> keys = new ArrayList<>();
        for (int i = 0; i < 10_000; i++) { MutableKey k = new MutableKey(i); m3.put(k, "v"); keys.add(k); }
        for (MutableKey k : keys) k.id += 1_000_000;                    // 넣은 뒤 키를 바꿈
        int removed = 0;
        for (MutableKey k : keys) if (m3.remove(k) != null) removed++;
        System.out.printf("키 10,000개를 넣고 키의 id를 바꾼 뒤 remove(같은 키 객체) → 지운 것 %,d개 · 맵 크기 %,d · containsKey %s%n", removed, m3.size(), m3.containsKey(keys.get(0)));
    }

    // ---------- ③ 리스너 ----------
    interface Listener { void on(String event); }
    static final class EventBus {
        static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
        static void register(Listener l) { LISTENERS.add(l); }
        static void unregister(Listener l) { LISTENERS.remove(l); }
        static void fire(String e) { for (Listener l : LISTENERS) l.on(e); }
    }
    static final class WeakEventBus {
        static final List<WeakReference<Listener>> LISTENERS = new CopyOnWriteArrayList<>();
        static void register(Listener l) { LISTENERS.add(new WeakReference<>(l)); }
        static int fire(String e) {
            int n = 0;
            for (WeakReference<Listener> w : LISTENERS) { Listener l = w.get(); if (l != null) { l.on(e); n++; } }
            return n;
        }
    }
    static final class Screen {
        final byte[] pixels = new byte[100 << 10];
        int events;
        final Listener listener = this::onEvent;               // 메서드 참조도 this를 잡음
        void onEvent(String e) { events++; }
        void open() { EventBus.register(listener); }
        void close(boolean unregister) { if (unregister) EventBus.unregister(listener); }
    }

    static void listener() throws Exception {
        for (boolean unregister : new boolean[] { false, true }) {
            EventBus.LISTENERS.clear();
            long base = floorMiB();
            List<WeakReference<Screen>> watch = new ArrayList<>();
            for (int i = 0; i < 1000; i++) {
                Screen sc = new Screen();
                sc.open();
                EventBus.fire("render");
                sc.close(unregister);
                watch.add(new WeakReference<>(sc));
            }
            long f = floorMiB();
            long alive = watch.stream().filter(w -> w.get() != null).count();
            System.out.printf("닫을 때 unregister %-3s → 살아 있는 Screen %,d개 · 바닥 +%d MiB · 버스의 리스너 %,d개%n", unregister ? "함" : "안 함", alive, f - base,
                    EventBus.LISTENERS.size());
        }
        // 약한 리스너 목록의 함정
        int[] got = new int[3];
        String tag = "log-" + System.nanoTime();
        WeakEventBus.register(e -> got[0]++);                     // 지역 변수(got)를 잡는 람다 — 아무도 붙잡지 않음
        WeakEventBus.register(e -> sink = e);                     // 아무것도 안 잡는 람다
        Screen kept = new Screen();
        WeakEventBus.register(kept.listener);                     // Screen이 필드로 붙잡는 리스너
        int before = WeakEventBus.fire("a");
        floorMiB();
        int after = WeakEventBus.fire("b");
        System.out.printf("약한 참조 리스너 목록: GC 전 이벤트 받은 리스너 %d개 → GC 후 %d개%n", before, after);
        System.out.printf("   지역 변수를 잡은 람다 %s · 아무것도 안 잡는 람다 %s · 필드로 쥔 리스너 %s%n",
                WeakEventBus.LISTENERS.get(0).get() == null ? "사라짐" : "남음", WeakEventBus.LISTENERS.get(1).get() == null ? "사라짐" : "남음",
                WeakEventBus.LISTENERS.get(2).get() == null ? "사라짐" : "남음");
        sink = tag;
        sink = kept;
    }

    // ---------- ④ 캡처 ----------
    static final List<Runnable> REGISTRY = new ArrayList<>();
    static final class Owner {
        final byte[] big = new byte[1000 << 10];
        int count;
        Runnable anonymousUnused() { return new Runnable() { public void run() { sink = "tick"; } }; }   // 바깥을 안 씀
        Runnable anonymousUses() { return new Runnable() { public void run() { count++; } }; }       // 바깥 필드를 씀
        Runnable lambdaUnused() { return () -> sink = "tick"; }
        Runnable lambdaUses() { return () -> count++; }
        Runnable staticNested() { return new Tick(); }
        static final class Tick implements Runnable { public void run() { sink = "tick"; } }
    }

    static void capture() throws Exception {
        Map<String, Function<Owner, Runnable>> kinds = new LinkedHashMap<>();
        kinds.put("익명 클래스(바깥 안 씀)", Owner::anonymousUnused);
        kinds.put("익명 클래스(바깥 필드 씀)", Owner::anonymousUses);
        kinds.put("람다(바깥 안 씀)", Owner::lambdaUnused);
        kinds.put("람다(바깥 필드 씀)", Owner::lambdaUses);
        kinds.put("static 중첩 클래스", Owner::staticNested);
        for (var e : kinds.entrySet()) {
            REGISTRY.clear();
            long base = floorMiB();
            for (int i = 0; i < 100; i++) REGISTRY.add(e.getValue().apply(new Owner()));
            long f = floorMiB();
            Runnable r = REGISTRY.get(0);
            boolean hasOuter = Arrays.stream(r.getClass().getDeclaredFields()).anyMatch(fd -> fd.getType() == Owner.class);
            System.out.printf("%-17s 100개를 오래 사는 목록에 등록 → 바닥 +%3d MiB · 콜백 클래스에 바깥 객체 필드 %s%n", e.getKey(), f - base, hasOuter ? "있음" : "없음");
        }
    }

    // ---------- ⑤ 다 쓴 칸 ----------
    static final class LeakyStack {
        Object[] elements = new Object[16];
        int size;
        void push(Object o) { if (size == elements.length) elements = Arrays.copyOf(elements, size * 2); elements[size++] = o; }
        Object pop() { return elements[--size]; }                                   // 칸을 안 비움
    }
    static final class CleanStack {
        Object[] elements = new Object[16];
        int size;
        void push(Object o) { if (size == elements.length) elements = Arrays.copyOf(elements, size * 2); elements[size++] = o; }
        Object pop() { Object o = elements[--size]; elements[size] = null; return o; }   // 다 쓴 칸을 비움
    }

    static void stack() throws Exception {
        long base = floorMiB();
        LeakyStack s1 = new LeakyStack();
        for (int i = 0; i < 100; i++) s1.push(new byte[1000 << 10]);
        while (s1.size > 0) s1.pop();
        System.out.printf("pop이 칸을 안 비움 → 스택 크기 0인데 바닥 +%d MiB%n", floorMiB() - base);
        sink = s1; s1 = null; sink = null;
        base = floorMiB();
        CleanStack s2 = new CleanStack();
        for (int i = 0; i < 100; i++) s2.push(new byte[1000 << 10]);
        while (s2.size > 0) s2.pop();
        System.out.printf("pop이 칸을 null로 → 스택 크기 0, 바닥 +%d MiB%n", floorMiB() - base);
        sink = s2;
    }

    // ---------- ⑥ 줄지 않는 용량 ----------
    static void capacity() throws Exception {
        long base = floorMiB();
        ArrayList<Object> list = new ArrayList<>();
        Object one = new Object();
        for (int i = 0; i < 10_000_000; i++) list.add(one);
        long full = floorMiB() - base;
        list.clear();
        long cleared = floorMiB() - base;
        list.trimToSize();
        long trimmed = floorMiB() - base;
        System.out.printf("ArrayList: 1,000만 개 +%d MiB → clear() 뒤 크기 %d, 바닥 +%d MiB → trimToSize() 뒤 +%d MiB%n", full, list.size(), cleared, trimmed);
        sink = list; list = null; sink = null;
        base = floorMiB();
        HashMap<Integer, Object> map = new HashMap<>();
        for (int i = 0; i < 1_000_000; i++) map.put(i, one);
        long mfull = floorMiB() - base;
        for (int i = 0; i < 1_000_000; i++) map.remove(i);
        long mempty = floorMiB() - base;
        System.out.printf("HashMap: 100만 개 +%d MiB → 모두 remove 뒤 크기 %d, 바닥 +%d MiB (내부 표 2^21칸은 그대로)%n", mfull, map.size(), mempty);
        sink = map;
    }

    // ---------- ⑦ 무한 큐 ----------
    static void queue() throws Exception {
        for (String kind : List.of("unbounded", "bounded")) for (String l : run("-Xmx64m", "LeakDemo", "queue1", kind)) System.out.println(l);
    }
    static void queueOne(boolean bounded) throws Exception {
        ExecutorService pool = bounded
                ? new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1000), new ThreadPoolExecutor.CallerRunsPolicy())
                : Executors.newFixedThreadPool(1);
        byte[] reserve = new byte[4 << 20];
        long s = System.nanoTime(), submitted = 0;
        StringBuilder trace = new StringBuilder(4096);
        long last = s;
        java.util.concurrent.atomic.AtomicLong done = new java.util.concurrent.atomic.AtomicLong();
        try {
            while (System.nanoTime() - s < 5_000_000_000L) {
                byte[] payload = new byte[10 << 10];
                pool.execute(() -> { long x = 0; for (int i = 0; i < 20_000; i++) x += payload[i & 1023]; sink = x; done.incrementAndGet(); });
                submitted++;
                if (System.nanoTime() - last > 1_000_000_000L) {
                    last = System.nanoTime();
                    int q = ((ThreadPoolExecutor) pool).getQueue().size();
                    trace.append(String.format(" %ds:큐%,d/힙%dMiB", (last - s) / 1_000_000_000L, q, used() >> 20));
                }
            }
            System.out.printf("%-34s 5초 · 제출 %,d · 처리 %,d · OOM 없음 ·%s%n", bounded ? "크기 1000 큐 + CallerRunsPolicy" : "newFixedThreadPool(무한 큐)", submitted, done.get(), trace);
        } catch (OutOfMemoryError e) {
            reserve = null;
            ((ThreadPoolExecutor) pool).getQueue().clear();
            System.out.printf("%-34s %.1f초에 OutOfMemoryError · 제출 %,d · 처리 %,d ·%s%n", bounded ? "크기 1000 큐 + CallerRunsPolicy" : "newFixedThreadPool(무한 큐)",
                    (System.nanoTime() - s) / 1e9, submitted, done.get(), trace);
        }
        pool.shutdownNow();
    }

    // ---------- ⑧ 히스토그램 비교 ----------
    static String histogram() throws Exception {
        MBeanServer server = ManagementFactory.getPlatformMBeanServer();
        return (String) server.invoke(new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram", new Object[] { null },
                new String[] { String[].class.getName() });
    }
    static Map<String, long[]> parse(String h) {
        Map<String, long[]> m = new HashMap<>();
        for (String line : h.lines().toList()) {
            String[] p = line.trim().split("\\s+");
            if (p.length >= 4 && p[0].endsWith(":")) m.put(p[3], new long[] { Long.parseLong(p[1]), Long.parseLong(p[2]) });
        }
        return m;
    }
    static void histo() throws Exception {
        // 누수가 섞인 '정상 서비스': 화면을 열고 닫으며 일부는 unregister를 잊음
        histogram();                                              // 진단 MBean 자체가 만드는 객체를 미리 만들어 둠
        for (int i = 0; i < 200; i++) { Screen sc = new Screen(); sc.open(); sc.close(i % 2 == 0); }
        String raw1 = histogram();                                // GC.class_histogram은 전체 GC 뒤 살아 있는 것만 셈
        for (int i = 0; i < 1000; i++) { Screen sc = new Screen(); sc.open(); sc.close(i % 2 == 0); sink = new byte[50 << 10]; }
        String raw2 = histogram();
        Map<String, long[]> h1 = parse(raw1), h2 = parse(raw2);
        record Diff(String cls, long inst, long bytes) {}
        List<Diff> diffs = new ArrayList<>();
        for (var e : h2.entrySet()) {
            if (e.getKey().contains("FillerElement")) continue;   // G1이 빈 틈을 메우는 채움 배열(쓰레기)은 뺌
            long[] b = h1.getOrDefault(e.getKey(), new long[2]);
            diffs.add(new Diff(e.getKey(), e.getValue()[0] - b[0], e.getValue()[1] - b[1]));
        }
        diffs.sort(Comparator.comparingLong(Diff::bytes).reversed());
        System.out.println("두 히스토그램 사이 바이트가 늘어난 상위 5개 (그사이 화면 1,000개를 열고 닫음, 그중 절반은 unregister를 잊음)");
        for (Diff d : diffs.subList(0, 5)) System.out.printf("   %-48s 객체 %+,8d개 · %+,12d 바이트%n", d.cls.replaceAll("0x[0-9a-f]+", "0x…"), d.inst, d.bytes);
        System.out.println("그중 우리 코드의 클래스(이름에 LeakDemo)만");
        diffs.stream().filter(d -> d.cls.contains("LeakDemo") && d.inst != 0).sorted(Comparator.comparingLong(Diff::inst).reversed())
                .forEach(d -> System.out.printf("   %-48s 객체 %+,8d개 · %+,12d 바이트%n", d.cls.replaceAll("0x[0-9a-f]+", "0x…"), d.inst, d.bytes));
    }
}
