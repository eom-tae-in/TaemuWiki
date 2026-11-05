import java.text.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** SimpleDateFormat을 여러 스레드가 함께 쓰면 */
public class SdfRace {
    static final SimpleDateFormat SDF = new SimpleDateFormat("yyyy-MM-dd");      // ❌ 공유
    static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd"); // ✅ 불변

    public static void main(String[] args) throws Exception {
        for (int round = 1; round <= 3; round++) {
            System.out.println("== " + round + "회차");
            run("SimpleDateFormat 공유 ", s -> {
                Date d = SDF.parse(s);
                return SDF.format(d);
            });
            run("DateTimeFormatter 공유", s -> DTF.format(LocalDate.parse(s, DTF)));
        }
    }

    interface Job { String apply(String s) throws Exception; }

    static void run(String name, Job job) throws Exception {
        String[] inputs = {"2026-01-15", "2026-10-23", "1999-12-31", "2000-02-29"};
        AtomicInteger wrong = new AtomicInteger(), errors = new AtomicInteger();
        Set<String> samples = ConcurrentHashMap.newKeySet();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<?>> fs = new ArrayList<>();
        for (int t = 0; t < 8; t++) {
            final int id = t;
            fs.add(pool.submit(() -> {
                for (int i = 0; i < 20_000; i++) {
                    String in = inputs[(i + id) % inputs.length];
                    try {
                        String out = job.apply(in);
                        if (!out.equals(in)) { wrong.incrementAndGet(); if (samples.size() < 2) samples.add(in + "→" + out); }
                    } catch (Exception e) {
                        errors.incrementAndGet(); if (samples.size() < 3) samples.add(e.getClass().getSimpleName());
                    }
                }
            }));
        }
        for (Future<?> f : fs) f.get();
        pool.shutdown();
        System.out.printf("   %s: 16만 번 중 틀린 결과 %d, 예외 %d %s%n", name, wrong.get(), errors.get(), samples.isEmpty() ? "" : samples);
    }
}
