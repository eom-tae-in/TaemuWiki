import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 안전한 지도를 써도 두 줄로 나눠 부르면 그 사이에 틈이 생겨요. */
public class MapSteps {
    static final int ROUNDS = 1_000;

    // #region claim
    static boolean claimInTwoSteps(
            ConcurrentHashMap<String, String> holder, String bike, String user,
            CyclicBarrier gate) throws Exception {
        boolean empty = !holder.containsKey(bike);   // 비었나?
        gate.await(5, TimeUnit.SECONDS);             // 기록
        if (empty) holder.put(bike, user);           // 그럼 내가
        return empty;
    }
    static boolean claimAtOnce(
            ConcurrentHashMap<String, String> holder, String bike, String user,
            CyclicBarrier gate) throws Exception {
        gate.await(5, TimeUnit.SECONDS);             // 기록
        return holder.putIfAbsent(bike, user) == null;
    }
    // #endregion

    interface Claim { boolean run(ConcurrentHashMap<String, String> h, String b, String u, CyclicBarrier g) throws Exception; }
    static int roundsWithTwoWinners(ExecutorService pool, Claim claim) throws Exception {
        int two = 0;
        for (int i = 0; i < ROUNDS; i++) {
            var holder = new ConcurrentHashMap<String, String>();
            var gate = new CyclicBarrier(2);
            var a = pool.submit(() -> claim.run(holder, "B17", "A", gate));
            var b = pool.submit(() -> claim.run(holder, "B17", "B", gate));
            if (a.get() & b.get()) two++;
        }
        return two;
    }

    static void together(ExecutorService pool, int threads, int each, Runnable step) throws Exception {
        var all = new ArrayList<Future<?>>();
        var go = new CyclicBarrier(threads);          // 함께 출발해야 겹쳐요
        for (int t = 0; t < threads; t++) all.add(pool.submit(() -> { go.await(); for (int i = 0; i < each; i++) step.run(); return null; }));
        for (var f : all) try { f.get(10, TimeUnit.SECONDS); } catch (ExecutionException e) { broken.merge(e.getCause().getClass().getSimpleName(), 1, Integer::sum); }
    }
    static final Map<String, Integer> broken = new ConcurrentHashMap<>();

    public static void main(String[] args) throws Exception {
        try (var pool = Executors.newFixedThreadPool(4)) {
            System.out.printf("containsKey 다음 put: %,d번 중 두 명 성공 %,d번%n", ROUNDS, roundsWithTwoWinners(pool, MapSteps::claimInTwoSteps));
            System.out.printf("putIfAbsent:          %,d번 중 두 명 성공 %,d번%n", ROUNDS, roundsWithTwoWinners(pool, MapSteps::claimAtOnce));

            var visits = new ConcurrentHashMap<String, Integer>(Map.of("가람역", 0));
            together(pool, 4, 25_000, () -> visits.put("가람역", visits.get("가람역") + 1));
            int two = visits.get("가람역");
            visits.put("가람역", 0);
            together(pool, 4, 25_000, () -> visits.merge("가람역", 1, Integer::sum));
            System.out.printf("10만 번 세기: get 다음 put %,d / merge %,d%n", two, visits.get("가람역"));

            // #region mutable
            var logs = new ConcurrentHashMap<String, List<Integer>>();
            logs.put("B17", new ArrayList<>());                    // 지도는 안전, 목록은 아님
            together(pool, 4, 5_000, () -> logs.get("B17").add(1));
            // #endregion
            int raw = logs.get("B17").size();
            // #region immutable
            var safe = new ConcurrentHashMap<String, List<Integer>>();
            together(pool, 4, 500, () -> safe.compute("B17", (k, old) -> {
                var next = new ArrayList<>(old == null ? List.<Integer>of() : old);
                next.add(1);
                return List.copyOf(next);                        // 새 목록으로 갈아 끼워요
            }));
            // #endregion
            System.out.printf("값이 ArrayList: 20,000개를 넣어 %,d개 남음, 도중에 난 예외 %s%n", raw, broken);
            System.out.printf("compute + 불변 목록: 2,000개를 넣어 %,d개 남음%n", safe.get("B17").size());

            var map = new ConcurrentHashMap<String, Integer>();
            var started = new CountDownLatch(1);
            var slow = pool.submit(() -> map.compute("B17", (k, v) -> { started.countDown(); sleep(300); return 1; }));
            started.await();
            long t = System.nanoTime();
            map.merge("B17", 1, Integer::sum);
            System.out.println("compute 안에서 300ms 쉬면, 같은 키를 바꾸려던 쪽도 약 " + Math.round((System.nanoTime() - t) / 1e8) * 100 + "ms 기다림, 결과 " + map);
            slow.get();
            if (two == 100_000 || visits.get("가람역") != 100_000 || safe.get("B17").size() != 2_000) throw new AssertionError();
        }
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}
