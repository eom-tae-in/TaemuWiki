import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/**
 * 17-10 성능 측정 방법론 — 평균이 숨기는 꼬리 지연, 여러 호출을 묶을 때의 꼬리 증폭, 닫힌 고리 부하 생성기의 조정된 누락,
 * 리틀의 법칙, 이용률과 대기 시간(하키 스틱), 암달의 법칙, 백분위수를 평균 내는 실수를 재요.
 *   javac -d out PerfMethod.java && java -Dstdout.encoding=UTF-8 -cp out PerfMethod
 */
public class PerfMethod {
    static volatile long sink;

    public static void main(String[] a) throws Exception {
        tail();
        fanout();
        coordinatedOmission();
        little();
        amdahl();
        averagingPercentiles();
    }

    // ---------- 도구 ----------
    /** 가장 가까운 순위(nearest-rank) 백분위수 */
    static double pct(double[] sorted, double p) { int k = (int) Math.ceil(p / 100.0 * sorted.length); return sorted[Math.max(0, Math.min(sorted.length - 1, k - 1))]; }
    static String summary(double[] ms) {
        double[] s = ms.clone();
        Arrays.sort(s);
        double mean = Arrays.stream(s).average().orElse(0);
        return String.format("평균 %.2f · p50 %.2f · p90 %.2f · p99 %.2f · p99.9 %.2f · 최대 %.2f ms (%,d개)", mean, pct(s, 50), pct(s, 90), pct(s, 99), pct(s, 99.9), s[s.length - 1], s.length);
    }
    static void spin(long nanos) { long end = System.nanoTime() + nanos; long x = 0; while (System.nanoTime() < end) x++; sink = x; }

    // =============== ① 평균이 숨기는 꼬리 ===============
    /** 요청 하나: 0.2 ms 계산 + 1%는 '느린 길'(20 ms 대기) */
    static void handle(SplittableRandom r) throws InterruptedException {
        spin(200_000);
        if (r.nextInt(100) == 0) Thread.sleep(20);
    }
    static double[] serve(int n) throws Exception {
        double[] lat = new double[n];
        SplittableRandom r = new SplittableRandom(1);
        for (int i = 0; i < n; i++) { long t = System.nanoTime(); handle(r); lat[i] = (System.nanoTime() - t) / 1e6; }
        return lat;
    }
    static double[] single;
    static void tail() throws Exception {
        System.out.println("① 평균이 숨기는 꼬리 — 요청 하나 = 계산 0.2 ms, 그중 1%는 20 ms 기다리는 느린 길 (요청 5,000개)");
        serve(500);
        single = serve(5_000);
        System.out.println("   " + summary(single));
    }

    // =============== ② 여러 호출을 묶으면 ===============
    static void fanout() {
        System.out.println("\n② 꼬리 증폭 — 화면 하나가 ①의 요청을 N개 병렬로 불러 '가장 느린 것'을 기다릴 때 (①의 측정값에서 무작위로 뽑아 10만 화면)");
        double[] s = single.clone();
        Arrays.sort(s);
        double p99 = pct(s, 99);
        SplittableRandom r = new SplittableRandom(7);
        for (int n : new int[] { 1, 5, 20, 50, 100 }) {
            double[] page = new double[100_000];
            int over = 0;
            for (int i = 0; i < page.length; i++) {
                double mx = 0;
                for (int k = 0; k < n; k++) mx = Math.max(mx, single[r.nextInt(single.length)]);
                page[i] = mx;
                if (mx > 5) over++;
            }
            Arrays.sort(page);
            System.out.printf("   N=%3d  화면 p50 %5.2f ms · p90 %5.2f ms · 느린 길(>5 ms)을 하나라도 만난 화면 %5.1f%% (이론 1-0.99^N = %5.1f%%)%n", n, pct(page, 50), pct(page, 90),
                    100.0 * over / page.length, 100 * (1 - Math.pow(1 - fracOver(s, 5), n)));
        }
    }
    static double fracOver(double[] sorted, double th) { int c = 0; for (double v : sorted) if (v > th) c++; return c / (double) sorted.length; }

    // =============== ③ 조정된 누락 ===============
    /** 서버: 요청 처리 0.5 ms, 그런데 1초마다 300 ms 동안 멈춤(긴 GC나 락을 흉내) */
    static final ReentrantLock lock = new ReentrantLock();
    static volatile boolean running;
    static void stallThread() {
        Thread.ofPlatform().daemon().start(() -> {
            while (running) {
                try { Thread.sleep(700); } catch (InterruptedException e) { return; }
                lock.lock();
                try { Thread.sleep(300); } catch (InterruptedException e) { } finally { lock.unlock(); }
            }
        });
    }
    static void request() { lock.lock(); try { spin(500_000); } finally { lock.unlock(); } }
    static void coordinatedOmission() throws Exception {
        System.out.println("\n③ 조정된 누락(coordinated omission) — 서버는 요청 0.5 ms, 1초마다 300 ms 멈춤. 4초 동안 초당 1,000개를 보내려 함");
        long dur = 4_000_000_000L;
        // 닫힌 고리: 응답이 와야 다음을 보냄
        running = true; stallThread();
        List<Double> closed = new ArrayList<>();
        long start = System.nanoTime(), next = start;
        while (System.nanoTime() - start < dur) {
            long now = System.nanoTime();
            if (now < next) { LockSupport.parkNanos(next - now); continue; }
            long t = System.nanoTime(); request(); closed.add((System.nanoTime() - t) / 1e6);
            next += 1_000_000;
            if (System.nanoTime() > next) next = System.nanoTime();          // 늦으면 '밀린 요청'을 버리고 지금부터 다시(흔한 구현)
        }
        running = false;
        Thread.sleep(1200);
        // 열린 고리: 예정 시각에 보낸 것으로 보고, 예정 시각부터 잼
        running = true; stallThread();
        List<Double> open = new ArrayList<>();
        start = System.nanoTime();
        long sched = start;
        while (sched - start < dur) {
            long now = System.nanoTime();
            if (now < sched) LockSupport.parkNanos(sched - now);
            request();
            open.add((System.nanoTime() - sched) / 1e6);                       // 의도한 시각부터
            sched += 1_000_000;
        }
        running = false;
        System.out.println("   닫힌 고리(응답 뒤 다음 요청, 밀리면 건너뜀): " + summary(closed.stream().mapToDouble(Double::doubleValue).toArray()));
        System.out.println("   열린 고리(예정 시각부터 잼):               " + summary(open.stream().mapToDouble(Double::doubleValue).toArray()));
    }

    // =============== ④ 리틀의 법칙과 대기 ===============
    record QRes(double lambda, double w, double l, double[] lat) {}
    /** M/M/1 흉내: 도착은 포아송(평균 간격 1/λ), 처리는 지수 분포(평균 S), 일꾼 1명 */
    static QRes queue(double rho, double serviceMs, int n) throws Exception {
        BlockingQueue<long[]> q = new LinkedBlockingQueue<>();
        double[] lat = new double[n];
        AtomicLong area = new AtomicLong();                         // ∑(시스템 안에 있던 시간) = 시스템 안 개수의 시간 적분
        SplittableRandom rs = new SplittableRandom(3), ra = new SplittableRandom(5);
        long[] svc = new long[n];
        for (int i = 0; i < n; i++) svc[i] = (long) (-Math.log(1 - rs.nextDouble()) * serviceMs * 1e6);
        Thread worker = Thread.ofPlatform().start(() -> {
            try {
                for (int i = 0; i < n; i++) {
                    long[] job = q.take();
                    spin(svc[(int) job[1]]);
                    long done = System.nanoTime();
                    lat[(int) job[1]] = (done - job[0]) / 1e6;
                }
            } catch (InterruptedException e) { }
        });
        double meanGapNs = serviceMs * 1e6 / rho;
        long t0 = System.nanoTime(), sched = t0;
        for (int i = 0; i < n; i++) {
            sched += (long) (-Math.log(1 - ra.nextDouble()) * meanGapNs);
            long now = System.nanoTime();
            if (now < sched) LockSupport.parkNanos(sched - now);
            q.put(new long[] { sched, i });
        }
        worker.join();
        long t1 = System.nanoTime();
        double total = (t1 - t0) / 1e6, sumLat = Arrays.stream(lat).sum();
        return new QRes(n / total, sumLat / n, sumLat / total, lat);
    }
    static void little() throws Exception {
        System.out.println("\n④ 리틀의 법칙 L = λ·W 와 이용률 — 일꾼 1명, 처리 시간 평균 1 ms(지수 분포), 도착은 무작위(포아송)");
        queue(0.5, 1.0, 2000);
        System.out.println("   이용률ρ   처리량λ(/ms)   평균 대기+처리 W   p99      시스템 안 평균 개수 L   λ·W    M/M/1 이론 W = S/(1-ρ)");
        for (double rho : new double[] { 0.3, 0.5, 0.7, 0.8, 0.9, 0.95 }) {
            QRes r = queue(rho, 1.0, 6000);
            double[] s = r.lat().clone();
            Arrays.sort(s);
            System.out.printf("   %4.2f      %6.3f        %7.2f ms      %6.2f ms     %6.2f            %6.2f      %6.2f ms%n", rho, r.lambda(), r.w(), pct(s, 99), r.l(), r.lambda() * r.w(), 1.0 / (1 - rho));
        }
    }

    // =============== ⑤ 암달의 법칙 ===============
    static long work(long n) { long s = 0; for (long i = 0; i < n; i++) s += (i * i) ^ (s >>> 7); return s; }
    static double job(int threads, long serial, long parallel) throws Exception {
        long t = System.nanoTime();
        sink = work(serial);                                            // 나눌 수 없는 부분
        Thread[] ts = new Thread[threads];
        for (int k = 0; k < threads; k++) { ts[k] = Thread.ofPlatform().start(() -> sink = work(parallel / threads)); }
        for (Thread x : ts) x.join();
        return (System.nanoTime() - t) / 1e6;
    }
    static void amdahl() throws Exception {
        System.out.printf("%n⑤ 암달의 법칙 — 나눌 수 없는 부분 비율 s, 스레드 1·2개 (CPU %d개)%n", Runtime.getRuntime().availableProcessors());
        long total = 400_000_000L;
        for (int r = 0; r < 3; r++) job(2, total / 10, total);          // 데우기
        for (double s : new double[] { 0.0, 0.1, 0.3, 0.5 }) {
            long ser = (long) (total * s), par = total - ser;
            double t1 = Double.MAX_VALUE, t2 = Double.MAX_VALUE;
            for (int r = 0; r < 3; r++) { t1 = Math.min(t1, job(1, ser, par)); t2 = Math.min(t2, job(2, ser, par)); }
            System.out.printf("   s = %.1f  1스레드 %6.1f ms · 2스레드 %6.1f ms · 빨라짐 %.2f배 (이론 1/(s+(1-s)/2) = %.2f배)%n", s, t1, t2, t1 / t2, 1 / (s + (1 - s) / 2));
        }
        System.out.println("   (부분 최적화) 전체의 20%를 차지하는 부분을 2배 빠르게 하면 1/(0.8+0.2/2) = " + String.format("%.2f배", 1 / (0.8 + 0.2 / 2))
                + " · 10배 빠르게 해도 " + String.format("%.2f배", 1 / (0.8 + 0.2 / 10)) + " · 무한히 빨라도 " + String.format("%.2f배", 1 / 0.8));
    }

    // =============== ⑥ 백분위수를 평균 내면 ===============
    static void averagingPercentiles() {
        System.out.println("\n⑥ 백분위수를 평균 내는 실수 — 서버 두 대의 p99를 평균 낸 값 vs 두 서버 요청을 합쳐 구한 p99");
        double[] a = new double[1000], b = new double[1000];
        SplittableRandom r = new SplittableRandom(11);
        for (int i = 0; i < 1000; i++) { a[i] = 5 + r.nextDouble() * 5; b[i] = r.nextInt(100) < 3 ? 200 + r.nextDouble() * 100 : 5 + r.nextDouble() * 5; }
        double[] sa = a.clone(), sb = b.clone(), all = new double[2000];
        Arrays.sort(sa); Arrays.sort(sb);
        System.arraycopy(a, 0, all, 0, 1000); System.arraycopy(b, 0, all, 1000, 1000);
        Arrays.sort(all);
        System.out.printf("   서버 A p99 %.1f ms · 서버 B(3%%가 느림) p99 %.1f ms → 둘의 평균 %.1f ms · 합친 요청의 p99 %.1f ms · 합친 요청의 평균 %.1f ms%n",
                pct(sa, 99), pct(sb, 99), (pct(sa, 99) + pct(sb, 99)) / 2, pct(all, 99), Arrays.stream(all).average().orElse(0));
    }
}
