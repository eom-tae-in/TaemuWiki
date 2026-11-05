import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 13-05 경쟁 조건과 임계 영역 실습 ①~⑦
 */
public class RaceDemo {
    public static void main(String[] args) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) counters();
        if (only.isEmpty() || only.contains("2")) bytecode();
        if (only.isEmpty() || only.contains("3")) lazyInit();
        if (only.isEmpty() || only.contains("4")) mapCheckThenAct();
        if (only.isEmpty() || only.contains("5")) oversell();
        if (only.isEmpty() || only.contains("6")) unsafeCollections();
        if (only.isEmpty() || only.contains("7")) smallN();
    }

    /** 스레드 n개를 동시에 출발시켜 task를 실행하고 걸린 ms */
    static long race(int n, Runnable task) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < n; i++) ts.add(Thread.ofPlatform().start(() -> { try { go.await(); } catch (InterruptedException e) { } task.run(); }));
        Thread.sleep(20);
        long t = System.nanoTime();
        go.countDown();
        for (Thread th : ts) th.join();
        return (System.nanoTime() - t) / 1_000_000;
    }

    // ① 다섯 가지 카운터
    static int plain;
    static volatile int vol;
    static int synced;
    static final Object LOCK = new Object();
    static final AtomicInteger atomic = new AtomicInteger();
    static final LongAdder adder = new LongAdder();

    static void counters() throws Exception {
        int threads = 4, per = 1_000_000;
        System.out.println("① 스레드 4개 × count++ 100만 번 (기대값 4,000,000), 각 3번 실행");
        String[] names = {"int count++", "volatile int count++", "synchronized 블록", "AtomicInteger.incrementAndGet", "LongAdder.increment"};
        for (int k = 0; k < 5; k++) {
            List<String> rs = new ArrayList<>();
            for (int run = 0; run < 3; run++) {
                plain = 0; vol = 0; synced = 0; atomic.set(0); adder.reset();
                final int kind = k;
                long ms = race(threads, () -> {
                    for (int i = 0; i < per; i++) {
                        switch (kind) {
                            case 0 -> plain++;
                            case 1 -> vol++;
                            case 2 -> { synchronized (LOCK) { synced++; } }
                            case 3 -> atomic.incrementAndGet();
                            default -> adder.increment();
                        }
                    }
                });
                long v = switch (kind) { case 0 -> plain; case 1 -> vol; case 2 -> synced; case 3 -> atomic.get(); default -> adder.sum(); };
                rs.add(String.format("%,d(%d ms)", v, ms));
            }
            System.out.printf("   %-30s %s%n", names[k], String.join(" · ", rs));
        }
    }

    // ② count++의 바이트코드
    static class Counter { int count; void inc() { count++; } }
    static void bytecode() throws Exception {
        Process p = new ProcessBuilder("javap", "-c", "-cp", System.getProperty("java.class.path"), "RaceDemo$Counter").redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked")).toList();
        p.waitFor();
        int i = 0;
        while (!lines.get(i).contains("void inc()")) i++;
        System.out.println("② javap -c Counter.inc()  // count++");
        for (int j = i + 2; j < lines.size() && !lines.get(j).contains("return"); j++) System.out.println("   " + lines.get(j).trim());
    }

    // ③ 확인 후 행동 — 게으른 초기화
    static class Expensive { static final AtomicInteger created = new AtomicInteger(); Expensive() { created.incrementAndGet(); try { Thread.sleep(10); } catch (InterruptedException e) { } } }
    static Expensive instance;
    static Expensive getInstance() { if (instance == null) instance = new Expensive(); return instance; }
    static synchronized Expensive getInstanceSync() { if (instance == null) instance = new Expensive(); return instance; }

    static void lazyInit() throws Exception {
        List<Integer> plainCounts = new ArrayList<>(), syncCounts = new ArrayList<>();
        Set<Integer> distinct = ConcurrentHashMap.newKeySet();
        for (int run = 0; run < 5; run++) {
            instance = null; Expensive.created.set(0); distinct.clear();
            race(8, () -> distinct.add(System.identityHashCode(getInstance())));
            plainCounts.add(Expensive.created.get());
            instance = null; Expensive.created.set(0);
            race(8, () -> getInstanceSync());
            syncCounts.add(Expensive.created.get());
        }
        System.out.println("③ 8스레드가 동시에 getInstance() (생성자 10 ms), 5번 실행 → 만들어진 객체 수: if (null) 그대로 " + plainCounts + " · synchronized " + syncCounts);
    }

    // ④ 스레드 안전한 Map이어도 "확인 후 넣기"는 경쟁
    static void mapCheckThenAct() throws Exception {
        for (int mode = 0; mode < 2; mode++) {
            ConcurrentHashMap<String, Object> map = new ConcurrentHashMap<>();
            AtomicInteger created = new AtomicInteger();
            List<Integer> counts = new ArrayList<>();
            for (int run = 0; run < 5; run++) {
                map.clear(); created.set(0);
                final int m = mode;
                race(8, () -> {
                    for (int i = 0; i < 1000; i++) {
                        String key = "k" + i;
                        if (m == 0) { if (!map.containsKey(key)) { created.incrementAndGet(); map.put(key, makeValue()); } }
                        else map.computeIfAbsent(key, k -> { created.incrementAndGet(); return makeValue(); });
                    }
                });
                counts.add(created.get());
            }
            System.out.println((mode == 0 ? "④ ConcurrentHashMap + containsKey 후 put" : "   ConcurrentHashMap.computeIfAbsent   ") + " → 키 1,000개에 만든 값 " + counts);
        }
    }

    /** 값을 만드는 데 약간의 시간(수 μs)이 걸린다고 치기 */
    static Object makeValue() { long x = 0; for (int i = 0; i < 2_000; i++) x += i * 31L; return new long[]{x}; }

    // ⑤ 데이터 경쟁 없는 경쟁 조건 — AtomicInteger로 재고 팔기
    static void oversell() throws Exception {
        for (int mode = 0; mode < 2; mode++) {
            List<Integer> left = new ArrayList<>();
            for (int run = 0; run < 5; run++) {
                AtomicInteger stock = new AtomicInteger(100);
                AtomicInteger sold = new AtomicInteger();
                final int m = mode;
                race(8, () -> {
                    while (true) {
                        if (m == 0) {
                            if (stock.get() <= 0) break;                  // 확인
                            try { Thread.sleep(1); } catch (InterruptedException e) { }   // 결제 처리(1 ms)
                            stock.decrementAndGet();                       // 행동
                            sold.incrementAndGet();
                        } else {
                            int s = stock.get();
                            if (s <= 0) break;
                            if (stock.compareAndSet(s, s - 1)) {           // 확인과 행동을 한 번에 — 하나 집어 둠
                                try { Thread.sleep(1); } catch (InterruptedException e) { }   // 결제 처리(1 ms)
                                sold.incrementAndGet();
                            }
                        }
                    }
                });
                left.add(stock.get());
            }
            System.out.println((mode == 0 ? "⑤ AtomicInteger 재고 100, get() 확인 후 decrement" : "   compareAndSet(s, s-1)으로 확인과 행동을 한 번에") + " → 남은 재고 " + left);
        }
    }

    // ⑥ 스레드 안전하지 않은 컬렉션
    static void unsafeCollections() throws Exception {
        List<String> hm = new ArrayList<>(), al = new ArrayList<>();
        for (int run = 0; run < 3; run++) {
            Map<Integer, Integer> map = new HashMap<>();
            AtomicInteger next = new AtomicInteger();
            race(4, () -> { for (int i = 0; i < 25_000; i++) { int k = next.getAndIncrement(); map.put(k, k); } });
            hm.add(String.format("%,d", map.size()));
            List<Integer> list = new ArrayList<>();
            AtomicReference<String> err = new AtomicReference<>("");
            race(4, () -> { try { for (int i = 0; i < 25_000; i++) list.add(i); } catch (RuntimeException e) { err.set(e.getClass().getSimpleName()); } });
            long nulls = list.stream().filter(Objects::isNull).count();
            al.add(String.format("size %,d, null %d%s", list.size(), nulls, err.get().isEmpty() ? "" : ", " + err.get()));
        }
        System.out.println("⑥ 4스레드가 서로 다른 키 10만 개를 HashMap.put → size " + hm + " (기대 100,000)");
        System.out.println("   4스레드가 ArrayList.add 2만 5천 번씩 → " + al + " (기대 100,000)");
    }

    // ⑦ 반복이 적으면 버그가 숨어요
    static void smallN() throws Exception {
        for (boolean v : new boolean[]{false, true}) {
            StringBuilder sb = new StringBuilder(v ? "   volatile int:" : "⑦ 2스레드 × count++ n번, 20번 실행 중 정답이 나온 횟수 — int:");
            for (int n : new int[]{1_000, 100_000, 10_000_000}) {
                int ok = 0;
                for (int run = 0; run < 20; run++) {
                    plain = 0; vol = 0;
                    if (v) race(2, () -> { for (int i = 0; i < n; i++) vol++; });
                    else race(2, () -> { for (int i = 0; i < n; i++) plain++; });
                    if ((v ? vol : plain) == 2 * n) ok++;
                }
                sb.append(String.format(" n=%,d → %d/20", n, ok));
            }
            System.out.println(sb);
        }
    }
}
