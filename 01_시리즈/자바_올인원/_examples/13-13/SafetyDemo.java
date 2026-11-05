import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 13-13 스레드 안전 설계 전략.
 *   java SafetyDemo       → ①~⑤ 전부
 */
public class SafetyDemo {
    public static void main(String[] a) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(a));
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        if (only.isEmpty() || only.contains("1")) dateFormat();
        if (only.isEmpty() || only.contains("2")) wordCount();
        if (only.isEmpty() || only.contains("3")) range();
        if (only.isEmpty() || only.contains("4")) wrongLock();
        if (only.isEmpty() || only.contains("5")) iteration();
    }

    static void run2(Runnable r) throws InterruptedException {
        Thread t1 = new Thread(r), t2 = new Thread(r);
        t1.start(); t2.start(); t1.join(); t2.join();
    }

    // ───────────── ① 공유 가변 객체 vs 불변 객체: 날짜 서식 ─────────────
    static final SimpleDateFormat SHARED_SDF = new SimpleDateFormat("yyyy-MM-dd");
    static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    static final ThreadLocal<SimpleDateFormat> TL_SDF = ThreadLocal.withInitial(() -> new SimpleDateFormat("yyyy-MM-dd"));

    static void dateFormat() throws Exception {
        System.out.println("① 두 스레드가 각 10만 번 \"2026-MM-dd\"를 파싱했다가 다시 문자열로 — 원래 문자열과 다르거나 예외 난 횟수");
        String[] inputs = new String[365];
        LocalDate d = LocalDate.of(2026, 1, 1);
        for (int i = 0; i < 365; i++) { inputs[i] = d.toString(); d = d.plusDays(1); }
        String[] names = { "static SimpleDateFormat 하나 공유", "부를 때마다 new SimpleDateFormat", "ThreadLocal<SimpleDateFormat>", "DateTimeFormatter (불변) 공유" };
        for (int m = 0; m < 4; m++) {
            final int mode = m;
            AtomicInteger wrong = new AtomicInteger(), exc = new AtomicInteger();
            Map<String, Integer> excTypes = new ConcurrentHashMap<>();
            long t0 = System.nanoTime();
            run2(() -> {
                for (int i = 0; i < 100_000; i++) {
                    String in = inputs[i % 365];
                    try {
                        String out = switch (mode) {
                            case 0 -> SHARED_SDF.format(SHARED_SDF.parse(in));
                            case 1 -> { SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd"); yield f.format(f.parse(in)); }
                            case 2 -> TL_SDF.get().format(TL_SDF.get().parse(in));
                            default -> DTF.format(LocalDate.parse(in, DTF));
                        };
                        if (!out.equals(in)) wrong.incrementAndGet();
                    } catch (ParseException | RuntimeException e) {
                        exc.incrementAndGet();
                        excTypes.merge(e.getClass().getSimpleName(), 1, Integer::sum);
                    }
                }
            });
            System.out.printf("   %-34s %6.0f ms · 틀린 결과 %,6d번 · 예외 %,6d번 %s%n", names[m], (System.nanoTime() - t0) / 1e6, wrong.get(), exc.get(), excTypes.isEmpty() ? "" : excTypes);
        }
    }

    // ───────────── ② 단어 세기: 공유 + 락 / 동시성 맵 / 한정 후 합치기 ─────────────
    static String[] words() {
        String[] w = new String[1_000_000];
        long x = 88172645463325252L;
        for (int i = 0; i < w.length; i++) { x ^= x << 13; x ^= x >>> 7; x ^= x << 17; w[i] = "w" + Math.floorMod(x, 1000); }
        return w;
    }

    static void wordCount() throws Exception {
        System.out.println("② 두 스레드가 각자 단어 500만 개(종류 1,000개)를 세어 하나의 결과로 (3번 중 가장 빠른 값)");
        String[] w = words();
        String[] names = { "synchronized(HashMap) 공유", "ConcurrentHashMap.merge 공유", "ConcurrentHashMap + LongAdder", "스레드마다 HashMap → 끝에 합치기" };
        for (int m = 0; m < 4; m++) {
            long best = Long.MAX_VALUE; long total = 0;
            for (int rep = 0; rep < 3; rep++) {
                Map<String, Integer> shared = new HashMap<>();
                ConcurrentHashMap<String, Integer> chm = new ConcurrentHashMap<>();
                ConcurrentHashMap<String, LongAdder> adders = new ConcurrentHashMap<>();
                List<Map<String, Integer>> locals = new CopyOnWriteArrayList<>();
                final int mode = m;
                long t0 = System.nanoTime();
                run2(() -> {
                    Map<String, Integer> mine = new HashMap<>();
                    for (int k = 0; k < 5; k++) for (String s : w) {
                        switch (mode) {
                            case 0 -> { synchronized (shared) { shared.merge(s, 1, Integer::sum); } }
                            case 1 -> chm.merge(s, 1, Integer::sum);
                            case 2 -> adders.computeIfAbsent(s, z -> new LongAdder()).increment();
                            default -> mine.merge(s, 1, Integer::sum);
                        }
                    }
                    if (mode == 3) locals.add(mine);
                });
                Map<String, Integer> result = switch (mode) {
                    case 0 -> shared;
                    case 1 -> chm;
                    case 2 -> { Map<String, Integer> r = new HashMap<>(); adders.forEach((k, v) -> r.put(k, v.intValue())); yield r; }
                    default -> { Map<String, Integer> r = new HashMap<>(); for (Map<String, Integer> l : locals) l.forEach((k, v) -> r.merge(k, v, Integer::sum)); yield r; }
                };
                best = Math.min(best, System.nanoTime() - t0);
                total = result.values().stream().mapToLong(Integer::longValue).sum();
            }
            System.out.printf("   %-34s %6.0f ms · 합계 %,d%n", names[m], best / 1e6, total);
        }
    }

    // ───────────── ③ 안전한 부품 둘 = 안전하지 않은 조합 ─────────────
    static final class NumberRange {
        private final AtomicInteger lower = new AtomicInteger(0), upper = new AtomicInteger(10);
        void setLower(int v) { if (v > upper.get()) throw new IllegalArgumentException(); work(); lower.set(v); }
        void setUpper(int v) { if (v < lower.get()) throw new IllegalArgumentException(); work(); upper.set(v); }
        boolean valid() { return lower.get() <= upper.get(); }
    }
    /** 검사와 대입 사이의 짧은 작업(로그, 감사 기록 등)을 흉내 — 약 0.1 μs */
    static void work() { for (int i = 0; i < 40; i++) Thread.onSpinWait(); }
    record Range(int lower, int upper) { Range { if (lower > upper) throw new IllegalArgumentException(); } }
    static final class SafeRange {
        private final AtomicReference<Range> r = new AtomicReference<>(new Range(0, 10));
        void setLower(int v) { r.updateAndGet(x -> { work(); return new Range(v, x.upper()); }); }
        void setUpper(int v) { r.updateAndGet(x -> { work(); return new Range(x.lower(), v); }); }
        boolean valid() { Range x = r.get(); return x.lower() <= x.upper(); }
    }

    interface RangeLike { void setLower(int v); void setUpper(int v); boolean valid(); }

    /** 두 행위자가 같은 배열을 동시에 훑으며 i번째 범위에 각자 setLower(8) / setUpper(5) — 13-09와 같은 방식 */
    static long[] rangeHarness(java.util.function.Supplier<RangeLike> make) throws Exception {
        final int BATCH = 50_000, BATCHES = 20;
        RangeLike[] rs = new RangeLike[BATCH];
        AtomicInteger epoch = new AtomicInteger();
        long[] rejected = new long[2];
        CountDownLatch[] latch = new CountDownLatch[1];
        Thread[] ts = new Thread[2];
        for (int k = 0; k < 2; k++) {
            final int me = k;
            ts[k] = new Thread(() -> {
                for (int b = 1; b <= BATCHES; b++) {
                    while (epoch.get() < b) Thread.onSpinWait();
                    for (int i = 0; i < BATCH; i++) {
                        try { if (me == 0) rs[i].setLower(8); else rs[i].setUpper(5); }
                        catch (IllegalArgumentException e) { rejected[me]++; }
                    }
                    latch[0].countDown();
                }
            });
            ts[k].setDaemon(true); ts[k].start();
        }
        long broken = 0;
        for (int b = 1; b <= BATCHES; b++) {
            for (int i = 0; i < BATCH; i++) rs[i] = make.get();
            latch[0] = new CountDownLatch(2);
            epoch.set(b);
            latch[0].await();
            for (int i = 0; i < BATCH; i++) if (!rs[i].valid()) broken++;
        }
        return new long[] { broken, rejected[0] + rejected[1] };
    }

    static void range() throws Exception {
        System.out.println("③ 범위 (0,10)에서 한 스레드는 setLower(8), 다른 스레드는 setUpper(5) — 100만 번");
        for (int round = 0; round < 2; round++) {
            long[] bad = rangeHarness(() -> { NumberRange r = new NumberRange(); return new RangeLike() {
                public void setLower(int v) { r.setLower(v); } public void setUpper(int v) { r.setUpper(v); } public boolean valid() { return r.valid(); } }; });
            long[] good = rangeHarness(() -> { SafeRange r = new SafeRange(); return new RangeLike() {
                public void setLower(int v) { r.setLower(v); } public void setUpper(int v) { r.setUpper(v); } public boolean valid() { return r.valid(); } }; });
            System.out.printf("   AtomicInteger 두 개       lower > upper %,7d번 · 한쪽 거부 %,7d번%n", bad[0], bad[1]);
            System.out.printf("   AtomicReference<Range>   lower > upper %,7d번 · 한쪽 거부 %,7d번%n", good[0], good[1]);
        }
    }
    static void await(CountDownLatch l) { try { l.await(); } catch (InterruptedException e) { throw new RuntimeException(e); } }

    // ───────────── ④ 엉뚱한 락으로 잠그기 ─────────────
    static final class BadListHelper<E> {
        final List<E> list = Collections.synchronizedList(new ArrayList<>());
        synchronized boolean putIfAbsent(E x) {                  // ← 헬퍼 객체의 락 (list의 락이 아님)
            boolean absent = !list.contains(x);
            if (absent) list.add(x);
            return absent;
        }
    }
    static final class GoodListHelper<E> {
        final List<E> list = Collections.synchronizedList(new ArrayList<>());
        boolean putIfAbsent(E x) {
            synchronized (list) {                                 // ← list 자신의 락 (synchronizedList가 쓰는 락)
                boolean absent = !list.contains(x);
                if (absent) list.add(x);
                return absent;
            }
        }
    }

    static void wrongLock() throws Exception {
        System.out.println("④ synchronizedList에 putIfAbsent — 한 스레드는 헬퍼로 0~9,999를, 다른 스레드는 list.add로 같은 수를 넣음");
        for (int kind = 0; kind < 2; kind++) {
            int dups = 0;
            for (int trial = 0; trial < 5; trial++) {
                List<Integer> list;
                Thread t1, t2;
                if (kind == 0) {
                    BadListHelper<Integer> h = new BadListHelper<>(); list = h.list;
                    t1 = new Thread(() -> { for (int i = 0; i < 10_000; i++) h.putIfAbsent(i); });
                    t2 = new Thread(() -> { for (int i = 0; i < 10_000; i++) synchronized (h.list) { if (!h.list.contains(i)) h.list.add(i); } });
                } else {
                    GoodListHelper<Integer> h = new GoodListHelper<>(); list = h.list;
                    t1 = new Thread(() -> { for (int i = 0; i < 10_000; i++) h.putIfAbsent(i); });
                    t2 = new Thread(() -> { for (int i = 0; i < 10_000; i++) synchronized (h.list) { if (!h.list.contains(i)) h.list.add(i); } });
                }
                t1.start(); t2.start(); t1.join(); t2.join();
                dups += list.size() - new HashSet<>(list).size();
            }
            System.out.printf("   %-40s 중복 %,d개 (5번 합)%n", kind == 0 ? "synchronized 메서드 (헬퍼의 락)" : "synchronized (list) (리스트의 락)", dups);
        }
    }

    // ───────────── ⑤ 반복 중 변경 ─────────────
    static void iteration() throws Exception {
        System.out.println("⑤ 한 스레드는 계속 add, 다른 스레드는 for-each로 1,000번 훑기");
        for (int kind = 0; kind < 3; kind++) {
            List<Integer> list = switch (kind) {
                case 0 -> Collections.synchronizedList(new ArrayList<>());
                case 1 -> Collections.synchronizedList(new ArrayList<>());
                default -> new CopyOnWriteArrayList<>();
            };
            for (int i = 0; i < 1000; i++) list.add(i);
            AtomicBoolean stop = new AtomicBoolean();
            AtomicLong adds = new AtomicLong();
            final int k = kind;
            Thread writer = new Thread(() -> {
                while (!stop.get()) { list.add(1); if (list.size() > 3000) { synchronized (list) { list.subList(1000, list.size()).clear(); } } adds.incrementAndGet(); }
            });
            writer.start();
            int cme = 0; long sum = 0;
            long t0 = System.nanoTime();
            for (int r = 0; r < 1000; r++) {
                try {
                    if (k == 1) { synchronized (list) { for (int v : list) sum += v; } }
                    else for (int v : list) sum += v;
                } catch (ConcurrentModificationException e) { cme++; }
            }
            long ms = (System.nanoTime() - t0) / 1_000_000;
            stop.set(true); writer.join();
            System.out.printf("   %-44s ConcurrentModificationException %,4d번 / 1,000 · 그동안 add %,d번 (%d ms)%n",
                    kind == 0 ? "synchronizedList, 그냥 for-each" : kind == 1 ? "synchronizedList, synchronized(list) 안에서" : "CopyOnWriteArrayList, 그냥 for-each", cme, adds.get(), ms);
        }
    }
}
