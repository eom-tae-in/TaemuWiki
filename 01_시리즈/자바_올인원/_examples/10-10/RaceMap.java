import java.util.*;
import java.util.concurrent.*;

/** 두 스레드가 같은 HashMap에 서로 다른 키를 넣으면 — 자바 8+에서도 원소가 사라진다 */
public class RaceMap {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        int lost = 0, trials = 20, per = 50_000;
        int minSize = Integer.MAX_VALUE;
        for (int t = 0; t < trials; t++) {
            Map<Integer, Integer> map = new HashMap<>();
            CountDownLatch go = new CountDownLatch(1);
            Future<?> a = pool.submit(() -> { go.await(); for (int i = 0; i < per; i++) map.put(i, i); return null; });
            Future<?> b = pool.submit(() -> { go.await(); for (int i = per; i < 2 * per; i++) map.put(i, i); return null; });
            go.countDown(); a.get(); b.get();
            int counted = 0; for (Integer k : map.keySet()) counted++;
            if (counted != 2 * per || map.size() != 2 * per) lost++;
            minSize = Math.min(minSize, counted);
        }
        pool.shutdown();
        System.out.printf("HashMap: %d번 중 %d번 원소 손실(가장 적게 남은 경우 %,d / %,d개)%n", trials, lost, minSize, 2 * per);

        Map<Integer, Integer> chm = new ConcurrentHashMap<>();
        ExecutorService pool2 = Executors.newFixedThreadPool(2);
        Future<?> a = pool2.submit(() -> { for (int i = 0; i < per; i++) chm.put(i, i); });
        Future<?> b = pool2.submit(() -> { for (int i = per; i < 2 * per; i++) chm.put(i, i); });
        a.get(); b.get(); pool2.shutdown();
        System.out.printf("ConcurrentHashMap: %,d / %,d개%n", chm.size(), 2 * per);
    }
}
