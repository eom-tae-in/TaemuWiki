import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

/**
 * 28-08 20년차의 사고방식 실습. "감" 대신 숫자로 판단하는 법칙 몇 가지를 직접 재요.
 * 실행: java -Dstdout.encoding=UTF-8 MindLab.java   (약 20초, 파일을 만들지 않아요)
 */
public class MindLab {
    public static void main(String[] args) throws Exception {
        amdahl();
        queueing();
        measuring();
        simplicity();
    }

    // ───────────── ① 암달의 법칙: 병렬로 빨라지는 한계 ─────────────
    static volatile long sink;

    static long burn(long iters) {                 // CPU만 쓰는 일
        long x = 0;
        for (long i = 0; i < iters; i++) x += (i * 31) ^ (x >>> 3);
        return x;
    }

    static void amdahl() throws Exception {
        int cpus = Runtime.getRuntime().availableProcessors();
        System.out.printf("① 암달의 법칙: 전체 일 중 직렬 부분 s가 있을 때 스레드 %d개의 속도 향상 (CPU %d개, 각 3번 중 최선)%n", cpus, cpus);
        long total = 400_000_000L;
        burn(50_000_000L);                         // 데우기
        for (double s : new double[]{0.0, 0.1, 0.3, 0.5}) {
            long serial = (long) (total * s), par = total - serial;
            long t1 = Long.MAX_VALUE, tn = Long.MAX_VALUE;
            for (int k = 0; k < 3; k++) {
                long t = System.nanoTime();
                sink = burn(serial) + burn(par);
                t1 = Math.min(t1, System.nanoTime() - t);
                t = System.nanoTime();
                sink = burn(serial);
                List<Thread> ts = new ArrayList<>();
                for (int i = 0; i < cpus; i++) ts.add(Thread.ofPlatform().start(() -> sink = burn(par / cpus)));
                for (Thread th : ts) th.join();
                tn = Math.min(tn, System.nanoTime() - t);
            }
            double theory = 1 / (s + (1 - s) / cpus);
            System.out.printf("  s = %.1f: 1스레드 %,4d ms → %d스레드 %,4d ms · 측정 %.2f배 · 이론 1/(s + (1-s)/%d) = %.2f배 · CPU가 무한이어도 최대 %s배%n",
                    s, t1 / 1_000_000, cpus, tn / 1_000_000, (double) t1 / tn, cpus, theory, s == 0 ? "∞" : String.format("%.1f", 1 / s));
        }
    }

    // ───────────── ② 대기열: 사용률이 오르면 지연은 어떻게 되나 ─────────────
    static void queueing() throws Exception {
        System.out.println("② 처리 시간 1 ms인 창구 1개에 무작위 간격(지수 분포)으로 요청이 올 때 — 사용률별 응답 시간");
        System.out.println("  (가) 계산으로 흉내 내기(린들리 식, 요청 20만 개, 도착 간격만 난수로 정하고 결과는 계산)");
        for (double rho : new double[]{0.5, 0.7, 0.8, 0.9, 0.95, 0.99}) {
            int n = 200_000;
            SplittableRandom r = new SplittableRandom(2808);
            double[] arrive = new double[n], resp = new double[n];
            double t = 0, wait = 0;
            for (int i = 0; i < n; i++) {
                double gap = -Math.log(1 - r.nextDouble()) / rho;          // 평균 간격 1/ρ ms → 사용률 ρ
                t += gap;
                if (i > 0) wait = Math.max(0, wait + 1.0 - gap);            // 린들리: 앞 사람의 대기 + 처리 - 간격
                arrive[i] = t;
                resp[i] = wait + 1.0;
            }
            double[] sorted = resp.clone();
            Arrays.sort(sorted);
            double mean = Arrays.stream(resp).average().orElse(0);
            // 리틀의 법칙을 따로 확인: 무작위 시각 2만 곳에서 '시스템 안의 요청 수'를 직접 세요
            SplittableRandom pick = new SplittableRandom(99);
            double horizon = arrive[n - 1], sum = 0;
            int samples = 20_000;
            for (int k = 0; k < samples; k++) {
                double at = horizon * 0.1 + pick.nextDouble() * horizon * 0.8;
                int hi = upper(arrive, at), cnt = 0;
                for (int i = hi - 1; i >= 0 && arrive[i] > at - 50_000; i--) if (arrive[i] + resp[i] > at) cnt++;
                sum += cnt;
            }
            double lambda = n / horizon;
            System.out.printf("    사용률 %2.0f%%: 평균 %6.2f ms · p50 %6.2f ms · p99 %7.2f ms · 이론 평균 1 + ρ/(2(1-ρ)) = %6.2f ms · L 직접 셈 %6.2f vs λ×W %6.2f%n",
                    rho * 100, mean, sorted[n / 2], sorted[(int) (n * 0.99)], 1 + rho / (2 * (1 - rho)), sum / samples, lambda * mean);
        }
        System.out.println("  (나) 진짜 스레드로(작업자 스레드 1개가 1 ms씩 바쁘게 일하고, 다른 스레드가 같은 간격으로 요청을 넣음, 요청 2,000개)");
        for (double rho : new double[]{0.5, 0.9}) {
            int n = 2_000;
            LinkedBlockingQueue<Long> q = new LinkedBlockingQueue<>();
            long[] resp = new long[n];
            Thread worker = Thread.ofPlatform().start(() -> {
                try {
                    for (int i = 0; i < n; i++) {
                        long arrived = q.take();
                        long end = System.nanoTime() + 1_000_000;
                        while (System.nanoTime() < end) Thread.onSpinWait();
                        resp[i] = System.nanoTime() - arrived;
                    }
                } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
            SplittableRandom r = new SplittableRandom(2808);
            long next = System.nanoTime();
            for (int i = 0; i < n; i++) {
                next += (long) (-Math.log(1 - r.nextDouble()) / rho * 1_000_000);
                while (System.nanoTime() < next) Thread.onSpinWait();
                q.put(System.nanoTime());
            }
            worker.join();
            long[] sorted = resp.clone();
            Arrays.sort(sorted);
            System.out.printf("    사용률 %2.0f%%: 평균 %.2f ms · p50 %.2f ms · p99 %.2f ms%n", rho * 100,
                    Arrays.stream(resp).average().orElse(0) / 1e6, sorted[n / 2] / 1e6, sorted[(int) (n * 0.99)] / 1e6);
        }
    }

    static int upper(double[] a, double key) {        // key보다 큰 첫 위치
        int lo = 0, hi = a.length;
        while (lo < hi) { int mid = (lo + hi) >>> 1; if (a[mid] <= key) lo = mid + 1; else hi = mid; }
        return lo;
    }

    // ───────────── ③ 측정을 의심하기: 결과를 안 쓰면 일이 사라져요 ─────────────
    static void measuring() {
        System.out.println("③ 같은 Math.sqrt 1억 번 — 결과를 버릴 때와 쓸 때 (각 5번 중 최소)");
        long discard = Long.MAX_VALUE, use = Long.MAX_VALUE;
        for (int k = 0; k < 5; k++) {
            long t = System.nanoTime();
            for (int i = 1; i <= 100_000_000; i++) { double d = Math.sqrt(i) * 1.0001; }   // 결과를 아무도 안 씀
            discard = Math.min(discard, System.nanoTime() - t);
            t = System.nanoTime();
            double acc = 0;
            for (int i = 1; i <= 100_000_000; i++) acc += Math.sqrt(i) * 1.0001;          // 결과를 씀
            sink = (long) acc;
            use = Math.min(use, System.nanoTime() - t);
        }
        System.out.printf("  결과를 버림 %,d ms(%.2f ns/회) · 결과를 씀 %,d ms(%.2f ns/회) → 앞쪽이 빠른 건 sqrt가 빨라서가 아니라 JIT이 쓸모없는 계산을 지워서%n",
                discard / 1_000_000, discard / 1e8, use / 1_000_000, use / 1e8);
    }

    // ───────────── ④ 단순함: 읽기 쉬운 코드의 값은 얼마인가 ─────────────
    static void simplicity() {
        System.out.println("④ int 1,000만 개 합 — for 문 vs 스트림 (데운 뒤 각 7번 중 최소)");
        int[] a = IntStream.range(0, 10_000_000).toArray();
        List<Integer> boxed = IntStream.range(0, 10_000_000).boxed().toList();
        long loop = best(() -> { long s = 0; for (int v : a) s += v; return s; });
        long stream = best(() -> IntStream.of(a).asLongStream().sum());
        long par = best(() -> IntStream.of(a).parallel().asLongStream().sum());
        long box = best(() -> boxed.stream().mapToLong(Integer::longValue).sum());
        long boxLoop = best(() -> { long s = 0; for (Integer v : boxed) s += v; return s; });
        System.out.printf("  int[] for 문 %d ms · IntStream %d ms · IntStream.parallel %d ms · List<Integer> 스트림 %d ms · List<Integer> for 문 %d ms%n",
                loop, stream, par, box, boxLoop);
    }

    interface Work { long run(); }

    static long best(Work w) {
        for (int i = 0; i < 3; i++) sink = w.run();
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 7; i++) {
            long t = System.nanoTime();
            sink = w.run();
            best = Math.min(best, System.nanoTime() - t);
        }
        return TimeUnit.NANOSECONDS.toMillis(best);
    }
}
