import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 초당 300건이 들어와 평균 80ms 머무를 때, 안에 있는 요청은 평균 몇 건일까요? 실제로 돌려서 세 봐요. */
public class Little {
    public static void main(String[] args) throws Exception {
        double perSec = 300; int seconds = 20; Random r = new Random(5);
        AtomicInteger inside = new AtomicInteger(), done = new AtomicInteger(); LongAdder stay = new LongAdder(); List<Double> times = Collections.synchronizedList(new ArrayList<>());
        AtomicBoolean stop = new AtomicBoolean(); List<Integer> samples = new ArrayList<>();
        Thread meter = Thread.ofPlatform().start(() -> { while (!stop.get()) { samples.add(inside.get()); try { Thread.sleep(1); } catch (InterruptedException e) { return; } } });
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            // region arrivals
            double next = System.nanoTime(); long end = System.nanoTime() + seconds * 1_000_000_000L;
            while (next < end) {
                next += -Math.log(1 - r.nextDouble()) / perSec * 1e9;                          // 도착 간격은 들쭉날쭉해요. 평균은 1/300초
                double ms = r.nextDouble() < 0.9 ? 40 + r.nextDouble() * 40 : 200 + r.nextDouble() * 80;   // 열에 하나는 200ms가 넘어요
                long wait = (long) next - System.nanoTime(); if (wait > 0) Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000));
                pool.submit(() -> {
                    long t = System.nanoTime(); inside.incrementAndGet();
                    try { Thread.sleep((long) ms); } finally { inside.decrementAndGet(); }
                    long took = System.nanoTime() - t; stay.add(took); times.add(took / 1e6); return done.incrementAndGet();
                });
            }
            // endregion
            stop.set(true); meter.join();
        }
        double rate = done.get() / (double) seconds, w = stay.sum() / 1e9 / done.get(); Collections.sort(times);
        double l = samples.stream().mapToInt(i -> i).average().orElse(0);
        System.out.printf("들어온 속도  초당 %.0f건%n머문 시간    평균 %.1fms, p99 %.0fms%n", rate, w * 1000, times.get((int) (times.size() * 0.99)));
        System.out.printf("곱한 값      %.0f × %.4f초 = %.1f건%n직접 센 값   평균 %.1f건, 가장 많을 때 %d건%n", rate, w, rate * w, l, Collections.max(samples));
        System.out.printf("p99로 곱하면 %.0f × %.3f초 = %.0f건  ← 평균과 상관없는 값%n", rate, times.get((int) (times.size() * 0.99)) / 1000, rate * times.get((int) (times.size() * 0.99)) / 1000);
    }
}
