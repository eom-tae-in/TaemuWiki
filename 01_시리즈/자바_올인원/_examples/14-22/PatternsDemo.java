import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.LockSupport;

/**
 * 14-22 동시성 실무 패턴 — 풀 고갈, 벌크헤드, 시간 제한, 마감 전파, 역압·부하 차단, 재시도, 서킷 브레이커.
 *   javac -d out PatternsDemo.java && java -Dstdout.encoding=UTF-8 -cp out PatternsDemo
 */
public class PatternsDemo {
    static long ms(long t0) { return (System.nanoTime() - t0) / 1_000_000; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new RuntimeException("interrupted"); } }
    static ThreadFactory named(String p) { AtomicInteger n = new AtomicInteger(); return r -> new Thread(r, p + "-" + n.incrementAndGet()); }
    static long pct(List<Long> xs, double p) {
        if (xs.isEmpty()) return -1;
        List<Long> s = new ArrayList<>(xs); Collections.sort(s);
        return s.get(Math.min(s.size() - 1, (int) Math.ceil(p * s.size()) - 1));
    }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        bulkhead();
        timeouts();
        deadline();
        backpressure();
        retries();
        breaker();
    }

    // ───────────── ① 풀 고갈과 벌크헤드 ─────────────
    static void bulkhead() throws Exception {
        System.out.println("① 요청 스레드 8개 서버: /pay(결제사가 1초 동안 응답 없음) 12건 뒤에 /menu(10 ms) 20건");
        for (boolean bh : new boolean[] { false, true }) {
            ThreadPoolExecutor pool = new ThreadPoolExecutor(8, 8, 0, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), named("req"));
            Semaphore payPermits = new Semaphore(3);
            Callable<String> pay = () -> {
                if (bh) {
                    if (!payPermits.tryAcquire()) return "503";
                    try { sleep(1000); return "200"; } finally { payPermits.release(); }
                }
                sleep(1000); return "200";
            };
            long t0 = System.nanoTime();
            List<Future<String>> pays = new ArrayList<>();
            for (int i = 0; i < 12; i++) pays.add(pool.submit(pay));
            sleep(50);
            List<Future<Long>> menus = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                long sub = System.nanoTime();
                menus.add(pool.submit(() -> { sleep(10); return (System.nanoTime() - sub) / 1_000_000; }));
                sleep(10);
            }
            List<Long> lat = new ArrayList<>();
            for (var f : menus) lat.add(f.get());
            Map<String, Integer> payRes = new TreeMap<>();
            for (var f : pays) payRes.merge(f.get(), 1, Integer::sum);
            System.out.printf("   %-30s /menu 지연 중앙 %5d ms · 최대 %5d ms   /pay 결과 %s · 전체 %,d ms%n",
                    bh ? "벌크헤드(/pay 동시 3개까지)" : "공유 풀(칸막이 없음)", pct(lat, 0.5), pct(lat, 1.0), payRes, ms(t0));
            pool.shutdown(); pool.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    // ───────────── ② 시간 제한은 스레드를 돌려주지 않는다 ─────────────
    static void timeouts() throws Exception {
        System.out.println("② 응답을 안 주는 서버에 소켓 read — 요청 4건에 get(200 ms) 시간 제한, 그 뒤 정상 요청 1건");
        ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        List<Socket> held = Collections.synchronizedList(new ArrayList<>());
        Thread acceptor = Thread.ofPlatform().daemon().start(() -> {
            try { while (true) held.add(server.accept()); } catch (IOException e) { }
        });
        String[] names = { "플랫폼 풀 4개, get 시간 제한만", "플랫폼 풀 4개, + cancel(true)", "가상 스레드, + cancel(true)", "플랫폼 풀 4개, 소켓 읽기 제한 150 ms" };
        for (int v = 0; v < 4; v++) {
            final int variant = v;
            ExecutorService ex = v == 2 ? Executors.newVirtualThreadPerTaskExecutor()
                    : new ThreadPoolExecutor(4, 4, 0, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), named("io"));
            AtomicInteger inFlight = new AtomicInteger();
            Map<String, Integer> ended = new ConcurrentSkipListMap<>();
            List<Socket> clients = Collections.synchronizedList(new ArrayList<>());
            Callable<String> call = () -> {
                inFlight.incrementAndGet();
                try (Socket s = new Socket(server.getInetAddress(), server.getLocalPort())) {
                    clients.add(s);
                    if (variant == 3) s.setSoTimeout(150);
                    int b = s.getInputStream().read();
                    ended.merge("응답 " + b, 1, Integer::sum);
                    return "ok";
                } catch (IOException e) {
                    ended.merge(e.getClass().getSimpleName(), 1, Integer::sum);
                    throw e;
                } finally { inFlight.decrementAndGet(); }
            };
            int timedOut = 0;
            List<Future<String>> fs = new ArrayList<>();
            for (int i = 0; i < 4; i++) fs.add(ex.submit(call));
            for (var f : fs) {
                try { f.get(200, TimeUnit.MILLISECONDS); }
                catch (TimeoutException e) { timedOut++; if (variant == 1 || variant == 2) f.cancel(true); }
                catch (ExecutionException e) { }
            }
            sleep(300);
            int busy = inFlight.get();
            long t1 = System.nanoTime(); String healthy;
            Future<String> h = ex.submit(() -> "정상");
            try { healthy = h.get(500, TimeUnit.MILLISECONDS) + " " + ms(t1) + " ms"; } catch (TimeoutException e) { healthy = "500 ms 안에 실행 못 함(풀이 막힘)"; }
            System.out.printf("   %-30s 시간 초과 %d건 · 0.5초 뒤 아직 read 중 %d개 · 끝난 방식 %s · 정상 요청: %s%n", names[v], timedOut, busy, ended, healthy);
            synchronized (clients) { for (Socket s : clients) s.close(); }   // 정리: 소켓을 닫으면 막힌 read가 풀려요
            ex.shutdownNow(); ex.awaitTermination(2, TimeUnit.SECONDS);
        }
        server.close();
        synchronized (held) { for (Socket s : held) s.close(); }
        acceptor.join(1000);
    }

    // ───────────── ③ 마감 시간 전파 ─────────────
    static void deadline() throws Exception {
        System.out.println("③ 하위 호출 3번(각 150 ms)을 차례로 하는 요청 — 손님은 300 ms만 기다려요");
        ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor();
        for (boolean propagate : new boolean[] { false, true }) {
            AtomicLong lastWorkEnd = new AtomicLong();
            AtomicInteger calls = new AtomicInteger();
            long t0 = System.nanoTime(), deadline = t0 + 300_000_000L;
            String result = "성공";
            for (int i = 0; i < 3; i++) {
                long timeout = propagate ? deadline - System.nanoTime() : 200_000_000L;
                if (timeout <= 0) { result = "마감 지남 → 호출 " + (i + 1) + "은 시작도 안 함"; break; }
                Future<?> f = ex.submit(() -> { calls.incrementAndGet(); sleep(150); lastWorkEnd.set(System.nanoTime()); });
                try { f.get(timeout, TimeUnit.NANOSECONDS); }
                catch (TimeoutException e) { f.cancel(true); result = "호출 " + (i + 1) + " 시간 초과"; break; }
            }
            long end = ms(t0);
            sleep(200);
            long wasted = Math.max(0, (lastWorkEnd.get() - deadline) / 1_000_000);
            System.out.printf("   %-26s 응답 @%3d ms (%s) · 하위 호출 %d번 · 손님이 떠난 뒤에도 한 일 %3d ms%n",
                    propagate ? "남은 시간을 넘겨줌(마감 전파)" : "호출마다 200 ms 제한", end, result, calls.get(), wasted);
        }
        ex.close();
    }

    // ───────────── ④ 역압과 부하 차단 ─────────────
    static void backpressure() throws Exception {
        System.out.println("④ 처리 능력 초당 100건(스레드 2개 × 20 ms)인데 초당 200건이 2초 동안 들어오면 (400건)");
        System.out.println("   (지연 = 요청이 '도착하기로 한 시각'부터 끝날 때까지)");
        String[] names = { "무제한 큐", "큐 10칸 + 거절(AbortPolicy)", "큐 10칸 + CallerRunsPolicy" };
        for (int v = 0; v < 3; v++) {
            BlockingQueue<Runnable> q = v == 0 ? new LinkedBlockingQueue<>() : new ArrayBlockingQueue<>(10);
            RejectedExecutionHandler rh = v == 2 ? new ThreadPoolExecutor.CallerRunsPolicy() : new ThreadPoolExecutor.AbortPolicy();
            ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 0, TimeUnit.MILLISECONDS, q, named("svc"), rh);
            List<Long> lat = Collections.synchronizedList(new ArrayList<>());
            List<Long> latSubmit = Collections.synchronizedList(new ArrayList<>());
            int rejected = 0, maxQ = 0;
            long t0 = System.nanoTime();
            for (int i = 0; i < 400; i++) {
                long intended = t0 + i * 5_000_000L;
                long now;
                while ((now = System.nanoTime()) < intended) LockSupport.parkNanos(intended - now);
                long submitted = System.nanoTime();
                try {
                    pool.execute(() -> { sleep(20); long d = System.nanoTime(); lat.add((d - intended) / 1_000_000); latSubmit.add((d - submitted) / 1_000_000); });
                } catch (RejectedExecutionException e) { rejected++; }
                maxQ = Math.max(maxQ, q.size());
            }
            long producerDone = ms(t0);
            pool.shutdown(); pool.awaitTermination(30, TimeUnit.SECONDS);
            System.out.printf("   %-28s 처리 %3d · 거절 %3d · 큐 최대 %3d · 지연 중앙 %,5d / p99 %,5d / 최대 %,5d ms · 넣기 끝 @%,d ms · 전체 %,d ms%n",
                    names[v], lat.size(), rejected, maxQ, pct(lat, 0.5), pct(lat, 0.99), pct(lat, 1.0), producerDone, ms(t0));
            if (v == 2) System.out.printf("   %-28s 같은 실행을 '넣은 시각'부터 재면: 중앙 %,d / p99 %,d / 최대 %,d ms ← 늦게 넣은 시간이 안 보여요%n",
                    "", pct(latSubmit, 0.5), pct(latSubmit, 0.99), pct(latSubmit, 1.0));
        }
    }

    // ───────────── ⑤ 재시도 — 바로 다시 vs 지수 백오프 + 지터 ─────────────
    static final Semaphore downstream = new Semaphore(4);
    static final AtomicLong attempts = new AtomicLong();
    static boolean tryDownstream() {
        attempts.incrementAndGet();
        if (!downstream.tryAcquire()) return false;            // 동시 4개를 넘으면 바로 "과부하" 실패
        try { sleep(20); return true; } finally { downstream.release(); }
    }
    static void retries() throws Exception {
        System.out.println("⑤ 동시에 4건만 처리하는 하위 서비스에 손님 40명이 한꺼번에 — 실패하면 어떻게 다시 시도하나");
        String[] names = { "재시도 없음", "바로 다시(최대 10만 번)", "지수 백오프 + 지터(최대 10번)" };
        for (int v = 0; v < 3; v++) {
            final int variant = v;
            attempts.set(0);
            AtomicInteger ok = new AtomicInteger();
            long t0 = System.nanoTime();
            try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int c = 0; c < 40; c++) ex.submit(() -> {
                    int max = variant == 0 ? 1 : variant == 1 ? 100_000 : 10;
                    for (int n = 0; n < max; n++) {
                        if (tryDownstream()) { ok.incrementAndGet(); return; }
                        if (variant == 2) {                      // full jitter: 0 ~ min(상한, 기본 × 2^n) 사이 아무 값
                            long cap = Math.min(400, 10L << n);
                            sleep(ThreadLocalRandom.current().nextLong(cap + 1));
                        }
                    }
                });
            }
            System.out.printf("   %-30s 성공 %2d/40 · 하위 서비스가 받은 시도 %,9d번 · 걸린 시간 %,5d ms%n", names[v], ok.get(), attempts.get(), ms(t0));
        }
    }

    // ───────────── ⑥ 서킷 브레이커 ─────────────
    static final class Breaker {
        enum S { CLOSED, OPEN, HALF_OPEN }
        private S state = S.CLOSED;
        private int fails;
        private long openedAt;
        private final int threshold; private final long openNanos;
        final AtomicInteger trips = new AtomicInteger();
        Breaker(int threshold, long openMs) { this.threshold = threshold; this.openNanos = openMs * 1_000_000; }
        synchronized boolean allow() {
            if (state == S.OPEN && System.nanoTime() - openedAt >= openNanos) { state = S.HALF_OPEN; return true; }   // 시험 호출 1건
            return state == S.CLOSED;
        }
        synchronized void success() { fails = 0; state = S.CLOSED; }
        synchronized void failure() {
            if (state == S.HALF_OPEN || (state == S.CLOSED && ++fails >= threshold)) { state = S.OPEN; openedAt = System.nanoTime(); fails = 0; trips.incrementAndGet(); }
        }
    }
    static void breaker() throws Exception {
        System.out.println("⑥ 하위 서비스가 처음 1초 동안 먹통(호출마다 100 ms 기다리다 시간 초과), 그 뒤 정상(5 ms) — 10 ms마다 요청, 1.6초 동안");
        for (boolean useBreaker : new boolean[] { false, true }) {
            Breaker br = new Breaker(5, 200);
            AtomicInteger downCalls = new AtomicInteger(), fastFail = new AtomicInteger(), slowFail = new AtomicInteger(), ok = new AtomicInteger();
            AtomicLong waitSum = new AtomicLong(), firstOkAfterRecovery = new AtomicLong(-1);
            long t0 = System.nanoTime();
            try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < 160; i++) {
                    long intended = t0 + i * 10_000_000L, now;
                    while ((now = System.nanoTime()) < intended) LockSupport.parkNanos(intended - now);
                    ex.submit(() -> {
                        long s = System.nanoTime();
                        try {
                            if (useBreaker && !br.allow()) { fastFail.incrementAndGet(); return; }
                            downCalls.incrementAndGet();
                            boolean healthy = System.nanoTime() - t0 >= 1_000_000_000L;
                            if (healthy) {
                                sleep(5); ok.incrementAndGet(); if (useBreaker) br.success();
                                long at = ms(t0); firstOkAfterRecovery.compareAndSet(-1, at);
                            } else {
                                sleep(100); slowFail.incrementAndGet(); if (useBreaker) br.failure();
                            }
                        } finally { waitSum.addAndGet(System.nanoTime() - s); }
                    });
                }
            }
            System.out.printf("   %-24s 하위 호출 %3d번 · 성공 %3d · 100 ms 기다린 실패 %3d · 바로 실패 %3d · 손님 대기 합 %,6d ms · 회복 후 첫 성공 @%,d ms · 차단기 열림 %d번%n",
                    useBreaker ? "서킷 브레이커(5번 실패→200 ms 열림)" : "차단기 없음", downCalls.get(), ok.get(), slowFail.get(), fastFail.get(),
                    waitSum.get() / 1_000_000, firstOkAfterRecovery.get(), br.trips.get());
        }
    }
}
