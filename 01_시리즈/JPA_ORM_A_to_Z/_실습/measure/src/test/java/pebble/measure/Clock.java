package pebble.measure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.sun.management.ThreadMXBean;

/** 여러 방법을 번갈아 실행하며 시간과 할당한 메모리를 모아요. 한 방법을 몰아서 재면 뒤쪽이 유리해져요. */
final class Clock {

    private static final ThreadMXBean THREADS = (ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();

    record Result(double medianMs, double p95Ms, double medianKb) {}

    private Clock() {}

    // #region rounds
    static Map<String, Result> compare(Map<String, Runnable> ways, int warmUp,
            int rounds) {
        Map<String, List<double[]>> samples = new LinkedHashMap<>();
        for (int i = -warmUp; i < rounds; i++) {   // 준비 실행은 버려요
            for (var way : ways.entrySet()) {
                long bytes = THREADS.getCurrentThreadAllocatedBytes();
                long start = System.nanoTime();
                way.getValue().run();
                long nanos = System.nanoTime() - start;
                bytes = THREADS.getCurrentThreadAllocatedBytes() - bytes;
                if (i >= 0) samples.computeIfAbsent(way.getKey(), k -> new ArrayList<>())
                        .add(new double[] {nanos / 1e6, bytes / 1024.0});
            }
        }
        Map<String, Result> results = new LinkedHashMap<>();
        samples.forEach((name, all) -> results.put(name,
                new Result(at(all, 0, 0.5), at(all, 0, 0.95), at(all, 1, 0.5))));
        return results;
    }
    // #endregion

    private static double at(List<double[]> all, int column, double q) {
        List<Double> sorted = new ArrayList<>(all.stream().map(a -> a[column]).toList());
        Collections.sort(sorted);
        return sorted.get((int) Math.min(sorted.size() - 1, Math.ceil(q * sorted.size()) - 1));
    }
}
