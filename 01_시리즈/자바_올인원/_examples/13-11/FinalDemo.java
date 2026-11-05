import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * 13-11 final 필드와 안전한 공개.
 *   java FinalDemo      → ①~⑤ 전부
 */
public class FinalDemo {
    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("alloc")) { allocChild(a[1].equals("f")); return; }
        System.out.println("JDK " + Runtime.version());
        staticEscape();
        listenerEscape();
        threadInCtor();
        reflection();
        cost();
    }

    // ───────────── ① 생성자에서 this를 static 필드로 흘림 ─────────────
    static volatile Leaky LEAK;
    static final class Leaky {
        final int x;
        final String name;
        Leaky() throws InterruptedException {
            LEAK = this;                       // ← 생성이 끝나기 전에 공개
            Thread.sleep(100);                 // (생성자가 하는 다른 일)
            x = 42;
            name = "완성";
        }
    }

    static void staticEscape() throws Exception {
        System.out.println("① 생성자 첫 줄에서 LEAK = this, 그 뒤 100 ms 후 final 필드 대입");
        Thread reader = new Thread(() -> {
            while (LEAK == null) Thread.onSpinWait();
            Leaky l = LEAK;
            System.out.printf("   다른 스레드가 본 값: x = %d, name = %s%n", l.x, l.name);
            try { Thread.sleep(200); } catch (InterruptedException e) { }
            System.out.printf("   200 ms 뒤 같은 객체:  x = %d, name = %s   ← final 필드가 '바뀌어' 보임%n", l.x, l.name);
        });
        reader.start();
        new Leaky();
        reader.join();
    }

    // ───────────── ② 생성자에서 리스너 등록 ─────────────
    static final class EventSource {
        private final List<Consumer<String>> listeners = new CopyOnWriteArrayList<>();
        void register(Consumer<String> l) { listeners.add(l); }
        void fire(String e) { for (Consumer<String> l : listeners) l.accept(e); }
    }

    static final class Counter {
        private final Map<String, Integer> counts;
        Counter(EventSource src) throws InterruptedException {
            src.register(this::onEvent);                             // 메서드 참조가 this를 붙잡아 밖으로 나감
            Thread.sleep(50);                                        // (설정 읽기 등)
            counts = new ConcurrentHashMap<>();
        }
        void onEvent(String e) { counts.merge(e, 1, Integer::sum); }
    }

    static final class SafeCounter {
        private final Map<String, Integer> counts = new ConcurrentHashMap<>();
        private SafeCounter() { }
        static SafeCounter create(EventSource src) {                  // 정적 팩터리: 다 만든 뒤 등록
            SafeCounter c = new SafeCounter();
            src.register(e -> c.counts.merge(e, 1, Integer::sum));
            return c;
        }
    }

    static void listenerEscape() throws Exception {
        System.out.println("② 다른 스레드가 1 ms마다 이벤트를 쏘는 중에 리스너를 생성자에서 등록");
        for (int kind = 0; kind < 2; kind++) {
            EventSource src = new EventSource();
            List<Throwable> errors = new CopyOnWriteArrayList<>();
            ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor();
            ex.scheduleAtFixedRate(() -> { try { src.fire("click"); } catch (Throwable t) { errors.add(t); } }, 0, 1, TimeUnit.MILLISECONDS);
            if (kind == 0) new Counter(src); else SafeCounter.create(src);
            Thread.sleep(100);
            ex.shutdownNow();
            String first = errors.isEmpty() ? "없음" : errors.get(0).getClass().getSimpleName() + ": " + errors.get(0).getMessage();
            System.out.printf("   %-34s 예외 %d번%n      첫 예외 %s%n", kind == 0 ? "생성자에서 register(this::onEvent)" : "정적 팩터리에서 다 만든 뒤 등록", errors.size(), first);
        }
    }

    // ───────────── ③ 생성자에서 스레드 시작 ─────────────
    static final class Worker {
        private final String name;
        private final int[] buffer;
        Worker(long prepMillis) throws InterruptedException {
            Thread t = new Thread(this::loop);   // this를 붙잡은 스레드
            t.start();                            // ← 아래 대입보다 먼저 시작
            if (prepMillis > 0) Thread.sleep(prepMillis);   // (다른 준비 작업)
            name = "worker-1";
            buffer = new int[16];
        }
        void loop() { System.out.printf("   새 스레드가 본 값: name = %s, buffer = %s%n", name, buffer == null ? "null" : "int[" + buffer.length + "]"); }
    }

    static void threadInCtor() throws Exception {
        System.out.println("③ 생성자 안에서 this::loop 스레드를 start()한 뒤 final 필드 대입 — 준비 작업 없음 3번 / 5 ms 준비 작업 3번");
        for (long prep : new long[] { 0, 0, 0, 5, 5, 5 }) { new Worker(prep); Thread.sleep(30); }
    }

    // ───────────── ④ 리플렉션으로 final 바꾸기 ─────────────
    static final class Point { private final int x; Point(int x) { this.x = x; } int x() { return x; } }
    record RPoint(int x) { }
    static final class Holder { static final Integer LIMIT = Integer.valueOf(10); }

    static void reflection() {
        System.out.println("④ setAccessible(true) 후 Field.set으로 final 필드 바꾸기");
        try {
            Point p = new Point(1);
            Field f = Point.class.getDeclaredField("x");
            f.setAccessible(true);
            f.setInt(p, 99);
            System.out.println("   일반 클래스의 final 인스턴스 필드 → 성공, x() = " + p.x());
        } catch (Exception e) { System.out.println("   일반 클래스 → " + e); }
        try {
            RPoint r = new RPoint(1);
            Field f = RPoint.class.getDeclaredField("x");
            f.setAccessible(true);
            f.setInt(r, 99);
            System.out.println("   레코드 → 성공, x() = " + r.x());
        } catch (Exception e) { System.out.println("   레코드의 필드 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        try {
            Field f = Holder.class.getDeclaredField("LIMIT");
            f.setAccessible(true);
            f.set(null, 20);
            System.out.println("   static final → 성공");
        } catch (Exception e) { System.out.println("   static final 필드 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
    }

    // ───────────── ⑤ 비용 ─────────────
    static final class F1 { final int v; F1(int v) { this.v = v; } }
    static final class P1 { int v; P1(int v) { this.v = v; } }
    static Object[] slots = new Object[1024];

    static void cost() throws Exception {
        System.out.println("⑤ 객체 1억 개 만들기 — final 필드 하나 vs 평범한 필드 하나 (각각 새 JVM 두 번, 8번 중 가장 빠른 값)");
        for (String m : new String[] { "p", "f", "p", "f" }) {
            Process p = new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "FinalDemo", "alloc", m)
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).reduce("", String::concat).strip();
            p.waitFor();
            System.out.printf("   %-12s %s%n", m.equals("f") ? "final int v" : "int v", out);
        }
    }
    static void allocChild(boolean fin) {
        long best = Long.MAX_VALUE;
        for (int rep = 0; rep < 8; rep++) {
            long t0 = System.nanoTime();
            if (fin) for (int i = 0; i < 100_000_000; i++) slots[i & 1023] = new F1(i);
            else for (int i = 0; i < 100_000_000; i++) slots[i & 1023] = new P1(i);
            best = Math.min(best, System.nanoTime() - t0);
        }
        System.out.printf("%.1f ms (%.2f ns/개)%n", best / 1e6, best / 1e8);
    }
}
