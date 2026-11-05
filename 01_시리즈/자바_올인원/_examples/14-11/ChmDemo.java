import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

/**
 * 14-11 동시성 컬렉션.
 *   java --add-opens java.base/java.util.concurrent=ALL-UNNAMED ChmDemo
 *   (⑥⑧은 ConcurrentHashMap 내부 필드를 리플렉션으로 엿봐요)
 */
public class ChmDemo {
    static void run(int n, IntConsumer body) throws InterruptedException {
        Thread[] ts = new Thread[n];
        for (int i = 0; i < n; i++) { final int id = i; ts[i] = new Thread(() -> body.accept(id)); }
        for (Thread t : ts) t.start();
        for (Thread t : ts) t.join();
    }
    /** 결정적인 의사 난수 (xorshift) */
    static int next(int[] s) { int x = s[0]; x ^= x << 13; x ^= x >>> 17; x ^= x << 5; s[0] = x; return x; }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        brokenHashMap();
        throughput();
        wordCount();
        initOnce();
        recursive();
        internals();
        iteration();
        sizeCells();
        copyOnWrite();
        skipList();
    }

    // ───────────── ① 여러 스레드가 HashMap에 쓰면 ─────────────
    static void brokenHashMap() throws Exception {
        System.out.println("① 스레드 2개가 서로 다른 키 50만 개씩 HashMap에 put — 기대 크기 1,000,000");
        for (int rep = 1; rep <= 5; rep++) {
            Map<Integer, Integer> m = new HashMap<>();
            AtomicReference<Throwable> err = new AtomicReference<>();
            run(2, id -> {
                try { for (int i = id; i < 1_000_000; i += 2) m.put(i, i); }
                catch (Throwable t) { err.compareAndSet(null, t); }
            });
            int found = 0;
            for (int i = 0; i < 1_000_000; i++) if (m.get(i) != null) found++;
            System.out.printf("   %d회차: size() %,9d · 실제로 찾아지는 키 %,9d · 잃어버린 키 %,7d%s%n", rep, m.size(), found, 1_000_000 - found,
                    err.get() == null ? "" : " · 예외 " + err.get().getClass().getSimpleName());
        }
    }

    // ───────────── ② 처리량 ─────────────
    static void throughput() throws Exception {
        System.out.println("② 스레드 4개, 키 10만 개, 읽기 90% · 쓰기 10%, 1초 — 초당 연산 수 (2번 중 큰 값)");
        String[] names = { "Hashtable", "synchronizedMap(HashMap)", "ConcurrentHashMap" };
        for (int kind = 0; kind < 3; kind++) {
            long best = 0;
            for (int rep = 0; rep < 2; rep++) {
                Map<Integer, Integer> m = kind == 0 ? new Hashtable<>() : kind == 1 ? Collections.synchronizedMap(new HashMap<>()) : new ConcurrentHashMap<>();
                for (int i = 0; i < 100_000; i++) m.put(i, i);
                AtomicBoolean stop = new AtomicBoolean();
                LongAdder ops = new LongAdder();
                Thread timer = new Thread(() -> { try { Thread.sleep(1000); } catch (InterruptedException e) { } stop.set(true); });
                timer.start();
                run(4, id -> {
                    int[] s = { 0x9E3779B9 ^ (id + 1) * 7919 };
                    long n = 0, sink = 0;
                    while (!stop.get()) {
                        for (int k = 0; k < 1000; k++) {
                            int r = next(s), key = (r >>> 1) % 100_000;
                            if ((next(s) & 0xFF) < 26) m.put(key, key);          // 26/256 ≈ 10% 쓰기
                            else { Integer v = m.get(key); if (v != null) sink += v; }
                        }
                        n += 1000;
                    }
                    ops.add(n + (sink & 0));
                });
                timer.join();
                best = Math.max(best, ops.sum());
            }
            System.out.printf("   %-26s %,13d 연산/초%n", names[kind], best);
        }
    }

    // ───────────── ③ 확인 후 행동 ─────────────
    static String[] WORDS = new String[1000];
    static { for (int i = 0; i < WORDS.length; i++) WORDS[i] = "w" + i; }

    static void wordCount() throws Exception {
        System.out.println("③ 단어 세기 — 스레드 4개가 각자 100만 단어(1,000종류)를 셈, 기대 합계 4,000,000");
        String[] names = { "get → put (따로따로)", "merge(w, 1, Integer::sum)", "computeIfAbsent(w, LongAdder).increment()", "synchronizedMap + get → put을 synchronized로" };
        for (int kind = 0; kind < 4; kind++) {
            ConcurrentHashMap<String, Integer> m = new ConcurrentHashMap<>();
            ConcurrentHashMap<String, LongAdder> la = new ConcurrentHashMap<>();
            Map<String, Integer> sm = Collections.synchronizedMap(new HashMap<>());
            final int k = kind;
            long t0 = System.nanoTime();
            run(4, id -> {
                int[] s = { 12345 + id * 777 };
                for (int i = 0; i < 1_000_000; i++) {
                    String w = WORDS[(next(s) >>> 1) % WORDS.length];
                    switch (k) {
                        case 0 -> { Integer c = m.get(w); m.put(w, c == null ? 1 : c + 1); }
                        case 1 -> m.merge(w, 1, Integer::sum);
                        case 2 -> la.computeIfAbsent(w, x -> new LongAdder()).increment();
                        default -> { synchronized (sm) { Integer c = sm.get(w); sm.put(w, c == null ? 1 : c + 1); } }
                    }
                }
            });
            long ms = (System.nanoTime() - t0) / 1_000_000;
            long total = k == 2 ? la.values().stream().mapToLong(LongAdder::sum).sum()
                       : (k == 3 ? sm : m).values().stream().mapToLong(Integer::longValue).sum();
            System.out.printf("   %-44s 합계 %,10d (잃음 %,9d) · %,5d ms%n", names[kind], total, 4_000_000 - total, ms);
        }
    }

    // ───────────── ④ 한 번만 만들기 ─────────────
    static final AtomicInteger CREATED = new AtomicInteger();
    static final class Expensive { Expensive() { CREATED.incrementAndGet(); for (int i = 0; i < 2000; i++) Thread.onSpinWait(); } }

    static void initOnce() throws Exception {
        System.out.println("④ 키 1,000개를 스레드 4개가 동시에 '없으면 만들어 넣기' — 비싼 객체가 몇 번 만들어지나");
        for (int kind = 0; kind < 2; kind++) {
            CREATED.set(0);
            ConcurrentHashMap<Integer, Expensive> m = new ConcurrentHashMap<>();
            final int k = kind;
            run(4, id -> {
                for (int i = 0; i < 1000; i++) {
                    if (k == 0) { if (m.get(i) == null) m.putIfAbsent(i, new Expensive()); }
                    else m.computeIfAbsent(i, x -> new Expensive());
                }
            });
            System.out.printf("   %-46s 맵 크기 %,d · 만들어진 객체 %,d개%n",
                    kind == 0 ? "get == null 이면 putIfAbsent(i, new Expensive())" : "computeIfAbsent(i, x -> new Expensive())", m.size(), CREATED.get());
        }
    }

    // ───────────── ⑤ computeIfAbsent 안에서 같은 맵을 고치면 ─────────────
    static ConcurrentHashMap<Integer, Long> memo;
    static long fib(int n) {
        if (n < 2) return n;
        return memo.computeIfAbsent(n, k -> fib(k - 1) + fib(k - 2));
    }
    static void recursive() {
        System.out.println("⑤ 메모이제이션 피보나치를 computeIfAbsent로 (함수 안에서 같은 맵을 또 고침)");
        for (int n : new int[] { 10, 20, 30 }) {
            memo = new ConcurrentHashMap<>();
            try { System.out.println("   fib(" + n + ") = " + fib(n) + " · 맵 크기 " + memo.size()); }
            catch (IllegalStateException e) { System.out.println("   fib(" + n + ") → IllegalStateException: " + e.getMessage() + " · 맵 크기 " + memo.size()); }
        }
        Map<Integer, Long> hm = new HashMap<>();
        try {
            Function<Integer, Long>[] f = new Function[1];
            f[0] = n -> n < 2 ? (long) n : hm.computeIfAbsent(n, k -> f[0].apply(k - 1) + f[0].apply(k - 2));
            System.out.println("   HashMap으로 fib(30) = " + f[0].apply(30));
        } catch (ConcurrentModificationException e) { System.out.println("   HashMap으로 fib(30) → ConcurrentModificationException (자바 9부터 감지)"); }
    }

    // ───────────── ⑥ 속 들여다보기 ─────────────
    static Field field(Class<?> c, String n) throws Exception { Field f = c.getDeclaredField(n); f.setAccessible(true); return f; }
    record SameHash(int id) implements Comparable<SameHash> {
        @Override public int hashCode() { return 42; }
        @Override public int compareTo(SameHash o) { return Integer.compare(id, o.id); }
    }
    static String binOf(ConcurrentHashMap<?, ?> m, Object key) throws Exception {
        Object[] tab = (Object[]) field(ConcurrentHashMap.class, "table").get(m);
        int h = key.hashCode(); h = (h ^ (h >>> 16)) & 0x7fffffff;
        Object bin = tab[(tab.length - 1) & h];
        return "표 길이 " + tab.length + " · 칸 종류 " + (bin == null ? "null" : bin.getClass().getSimpleName());
    }
    static void internals() throws Exception {
        System.out.println("⑥ ConcurrentHashMap 속 — 표 길이와 칸(bin) 종류");
        ConcurrentHashMap<Integer, Integer> m = new ConcurrentHashMap<>();
        Field table = field(ConcurrentHashMap.class, "table");
        StringBuilder sb = new StringBuilder();
        int last = -1;
        for (int i = 1; i <= 200; i++) {
            m.put(i, i);
            int len = ((Object[]) table.get(m)).length;
            if (len != last) { sb.append(String.format("%d개 → %d칸 · ", i, len)); last = len; }
        }
        System.out.println("   new ConcurrentHashMap<>()에 차례로 put: 처음 table=null(게으른 생성) · " + sb.substring(0, sb.length() - 3));
        System.out.println("   해시가 모두 42인 키를 하나씩 넣을 때 (같은 칸에 몰림):");
        ConcurrentHashMap<SameHash, Integer> c = new ConcurrentHashMap<>();
        for (int i = 1; i <= 11; i++) {
            c.put(new SameHash(i), i);
            if (i >= 7) System.out.println("     " + i + "개: " + binOf(c, new SameHash(0)));
        }
    }

    // ───────────── ⑦ 반복 중 변경 ─────────────
    static void iteration() throws Exception {
        System.out.println("⑦ 반복 도중 맵이 바뀌면");
        Map<Integer, Integer> hm = new HashMap<>();
        for (int i = 0; i < 10; i++) hm.put(i, i);
        try { for (Integer k : hm.keySet()) if (k == 3) hm.put(100, 100); System.out.println("   HashMap: 예외 없음"); }
        catch (ConcurrentModificationException e) { System.out.println("   HashMap: 반복 중 put → ConcurrentModificationException"); }
        for (int rep = 1; rep <= 3; rep++) {
            ConcurrentHashMap<Integer, Integer> m = new ConcurrentHashMap<>();
            for (int i = 0; i < 100_000; i++) m.put(i, i);
            CountDownLatch go = new CountDownLatch(1);
            Thread writer = new Thread(() -> { try { go.await(); } catch (InterruptedException e) { } for (int i = 100_000; i < 200_000; i++) m.put(i, i); });
            writer.start();
            int seen = 0;
            go.countDown();
            for (Integer k : m.keySet()) seen++;
            writer.join();
            System.out.printf("   ConcurrentHashMap %d회차: 시작 때 10만 개, 반복 중 다른 스레드가 10만 개 추가 → 반복이 본 키 %,d개 (예외 없음)%n", rep, seen);
        }
    }

    // ───────────── ⑧ size()와 카운터 칸 ─────────────
    static void sizeCells() throws Exception {
        System.out.println("⑧ size()는 LongAdder처럼 센다");
        ConcurrentHashMap<Integer, Integer> m = new ConcurrentHashMap<>();
        Field cells = field(ConcurrentHashMap.class, "counterCells"), base = field(ConcurrentHashMap.class, "baseCount");
        for (int i = 0; i < 1000; i++) m.put(i, i);
        System.out.println("   한 스레드로 1,000개: baseCount=" + base.get(m) + " · counterCells=" + (cells.get(m) == null ? "null" : ((Object[]) cells.get(m)).length + "칸"));
        run(8, id -> { for (int i = 0; i < 100_000; i++) m.put(1000 + id * 100_000 + i, i); });
        Object[] cs = (Object[]) cells.get(m);
        System.out.println("   스레드 8개가 80만 개 더: baseCount=" + base.get(m) + " · counterCells=" + (cs == null ? "null" : cs.length + "칸") + " · size()=" + m.size() + " · mappingCount()=" + m.mappingCount());
        AtomicBoolean stop = new AtomicBoolean();
        Thread w = new Thread(() -> { int i = 0; while (!stop.get()) { m.put(-1 - (i % 1000), i); m.remove(-1 - (i % 1000)); i++; } });
        w.start();
        TreeSet<Integer> sizes = new TreeSet<>();
        for (int i = 0; i < 100_000; i++) sizes.add(m.size());
        stop.set(true); w.join();
        System.out.println("   다른 스레드가 넣고 빼는 동안 size()를 10만 번 읽은 값의 종류: " + sizes + " (그때그때의 추정치)");
    }

    // ───────────── ⑨ CopyOnWriteArrayList ─────────────
    static void copyOnWrite() throws Exception {
        System.out.println("⑨ CopyOnWriteArrayList");
        CopyOnWriteArrayList<Integer> cow = new CopyOnWriteArrayList<>(List.of(1, 2, 3));
        Iterator<Integer> it = cow.iterator();
        cow.add(4); cow.remove(Integer.valueOf(1));
        List<Integer> seen = new ArrayList<>(); it.forEachRemaining(seen::add);
        String rm;
        try { cow.iterator().remove(); rm = "됨"; } catch (UnsupportedOperationException e) { rm = "UnsupportedOperationException"; } catch (IllegalStateException e) { rm = "IllegalStateException"; }
        System.out.println("   반복자를 만든 뒤 4 추가·1 삭제 → 반복자가 본 것 " + seen + " · 지금 리스트 " + cow + " · iterator().remove() → " + rm);

        for (int n : new int[] { 10_000, 50_000 }) {
            long t0 = System.nanoTime();
            List<Integer> c = new CopyOnWriteArrayList<>();
            for (int i = 0; i < n; i++) c.add(i);
            long t1 = System.nanoTime();
            List<Integer> s = Collections.synchronizedList(new ArrayList<>());
            for (int i = 0; i < n; i++) s.add(i);
            long t2 = System.nanoTime();
            System.out.printf("   add %,d번: CopyOnWriteArrayList %,d ms · synchronizedList %.1f ms%n", n, (t1 - t0) / 1_000_000, (t2 - t1) / 1e6);
        }

        System.out.println("   리스너 100개 목록 — 읽는 스레드 3개가 1초 동안 전체를 돌며 호출, 쓰는 스레드 1개가 1 ms마다 추가·삭제");
        for (int kind = 0; kind < 2; kind++) {
            List<Runnable> list = kind == 0 ? new CopyOnWriteArrayList<>() : Collections.synchronizedList(new ArrayList<>());
            LongAdder calls = new LongAdder();
            for (int i = 0; i < 100; i++) list.add(calls::increment);
            AtomicBoolean stop = new AtomicBoolean();
            LongAdder passes = new LongAdder();
            final int k = kind;
            Thread writer = new Thread(() -> {
                while (!stop.get()) {
                    Runnable r = calls::increment;
                    list.add(r); list.remove(r);
                    try { Thread.sleep(1); } catch (InterruptedException e) { return; }
                }
            });
            Thread timer = new Thread(() -> { try { Thread.sleep(1000); } catch (InterruptedException e) { } stop.set(true); });
            writer.start(); timer.start();
            run(3, id -> {
                while (!stop.get()) {
                    if (k == 0) for (Runnable r : list) r.run();
                    else synchronized (list) { for (Runnable r : list) r.run(); }
                    passes.increment();
                }
            });
            writer.join(); timer.join();
            System.out.printf("   %-26s 목록 전체 돌기 %,9d번/초%n", kind == 0 ? "CopyOnWriteArrayList" : "synchronizedList(+반복 잠금)", passes.sum());
        }
    }

    // ───────────── ⑩ ConcurrentSkipListMap ─────────────
    static void skipList() throws Exception {
        System.out.println("⑩ 정렬된 맵 — 스레드 4개, 키 10만 개, 읽기 90% · 쓰기 10%, 1초");
        for (int kind = 0; kind < 2; kind++) {
            NavigableMap<Integer, Integer> m = kind == 0 ? Collections.synchronizedNavigableMap(new TreeMap<>()) : new ConcurrentSkipListMap<>();
            for (int i = 0; i < 100_000; i++) m.put(i, i);
            AtomicBoolean stop = new AtomicBoolean();
            LongAdder ops = new LongAdder();
            Thread timer = new Thread(() -> { try { Thread.sleep(1000); } catch (InterruptedException e) { } stop.set(true); });
            timer.start();
            run(4, id -> {
                int[] s = { 0x2545F491 ^ (id + 1) * 104729 };
                long n = 0, sink = 0;
                while (!stop.get()) {
                    for (int q = 0; q < 1000; q++) {
                        int r = next(s), key = (r >>> 1) % 100_000;
                        if ((next(s) & 0xFF) < 26) m.put(key, key);
                        else { Integer v = m.get(key); if (v != null) sink += v; }
                    }
                    n += 1000;
                }
                ops.add(n + (sink & 0));
            });
            timer.join();
            System.out.printf("   %-34s %,13d 연산/초%n", kind == 0 ? "synchronizedNavigableMap(TreeMap)" : "ConcurrentSkipListMap", ops.sum());
        }
    }
}
