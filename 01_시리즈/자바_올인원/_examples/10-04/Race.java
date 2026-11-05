import java.util.*;
import java.util.concurrent.*;

/** 두 스레드: 한쪽은 반복, 한쪽은 추가 — fail-fast는 '보장'이 아니라 '최선의 노력'이다 */
public class Race {
    public static void main(String[] args) throws Exception {
        Map<String, Integer> outcome = new TreeMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        for (int trial = 0; trial < 300; trial++) {
            List<Integer> list = new ArrayList<>();
            for (int i = 0; i < 2_000; i++) list.add(i);
            CountDownLatch go = new CountDownLatch(1);
            Future<?> writer = pool.submit(() -> { go.await(); for (int i = 0; i < 50; i++) list.add(i); return null; });
            Future<String> reader = pool.submit(() -> {
                go.await();
                long sum = 0;
                try { for (int x : list) sum += x; return "예외 없음"; }
                catch (ConcurrentModificationException e) { return "ConcurrentModificationException"; }
                catch (RuntimeException e) { return e.getClass().getSimpleName(); }
            });
            go.countDown();
            writer.get();
            outcome.merge(reader.get(), 1, Integer::sum);
        }
        pool.shutdown();
        System.out.println("300번 시도 결과: " + outcome);
    }
}
