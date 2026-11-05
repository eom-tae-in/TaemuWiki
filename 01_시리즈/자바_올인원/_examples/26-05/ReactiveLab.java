import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Flow;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.SubmissionPublisher;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 26-05 리액티브 vs 가상 스레드 — ① 배압(Flow·SubmissionPublisher vs 무제한 큐 vs 블로킹 큐),
 * ② 같은 요청을 콜백 조합(CompletableFuture + 논블로킹 타이머) · 가상 스레드 · 플랫폼 풀로,
 * ③ 예외가 났을 때 스택 트레이스에 무엇이 남나. 외부 라이브러리 없이 JDK만 써요.
 */
public class ReactiveLab {

    public static void main(String[] args) throws Exception {
        backpressure();
        sameWorkThreeWays();
        stackTraces();
    }

    // ---------- ① 배압 ----------

    static final int ITEMS = 1000;

    static void backpressure() throws Exception {
        System.out.println("① 빠른 생산자(항목 " + ITEMS + "개) → 느린 소비자(항목마다 1ms) — 버퍼 16칸");
        flow(true);
        flow(false);
        unbounded();
        blockingQueue();
        System.out.println();
    }

    /** Flow 규약: 소비자가 request(n)으로 '받을 수 있는 만큼'만 요구해요. */
    static void flow(boolean blockOnFull) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicInteger consumed = new AtomicInteger();
        AtomicInteger dropped = new AtomicInteger();
        AtomicLong consumerEnd = new AtomicLong();
        ExecutorService consumerThread = Executors.newSingleThreadExecutor();
        int maxLag = 0;
        long t0 = System.nanoTime();
        try (SubmissionPublisher<Integer> pub = new SubmissionPublisher<>(consumerThread, 16)) {
            pub.subscribe(new Flow.Subscriber<>() {
                Flow.Subscription s;
                public void onSubscribe(Flow.Subscription s) { this.s = s; s.request(1); }
                public void onNext(Integer item) {
                    sleep(1);
                    consumed.incrementAndGet();
                    s.request(1);                                     // 하나 처리했으니 하나 더
                }
                public void onError(Throwable t) { done.countDown(); }
                public void onComplete() { consumerEnd.set(System.nanoTime()); done.countDown(); }
            });
            for (int i = 0; i < ITEMS; i++) {
                if (blockOnFull) pub.submit(i);                       // 버퍼가 차면 생산자가 기다려요
                else pub.offer(i, (sub, item) -> { dropped.incrementAndGet(); return false; });   // 차면 버려요
                maxLag = Math.max(maxLag, pub.estimateMaximumLag());
            }
            long producerMs = (System.nanoTime() - t0) / 1_000_000;
            pub.close();
            done.await();
            System.out.printf("  %-38s 생산자 %4d ms · 소비자 %4d ms | 처리 %4d · 버림 %3d | 쌓인 최대 %4d개%n",
                    blockOnFull ? "Flow + submit(차면 생산자가 기다림)" : "Flow + offer(차면 버림)",
                    producerMs, (consumerEnd.get() - t0) / 1_000_000, consumed.get(), dropped.get(), maxLag);
        } finally {
            consumerThread.shutdown();
        }
    }

    /** 배압이 없으면: 생산자는 곧바로 끝나고, 못 처리한 항목이 메모리에 쌓여요. */
    static void unbounded() throws Exception {
        BlockingQueue<Integer> q = new LinkedBlockingQueue<>();
        int[] peak = {0};
        Thread consumer = Thread.ofPlatform().start(() -> {
            for (int n = 0; n < ITEMS; n++) {
                try { q.take(); } catch (InterruptedException e) { return; }
                sleep(1);
            }
        });
        long t0 = System.nanoTime();
        for (int i = 0; i < ITEMS; i++) {
            q.add(i);
            peak[0] = Math.max(peak[0], q.size());
        }
        long producerMs = (System.nanoTime() - t0) / 1_000_000;
        consumer.join();
        System.out.printf("  %-38s 생산자 %4d ms · 소비자 %4d ms | 처리 %4d · 버림 %3d | 쌓인 최대 %4d개%n",
                "배압 없음(무제한 큐)", producerMs, (System.nanoTime() - t0) / 1_000_000, ITEMS, 0, peak[0]);
    }

    /** 가상 스레드 방식의 배압: 크기가 정해진 블로킹 큐에 put하면 차 있을 때 생산자가 기다려요. */
    static void blockingQueue() throws Exception {
        BlockingQueue<Integer> q = new ArrayBlockingQueue<>(16);
        int[] peak = {0};
        long t0 = System.nanoTime();
        long[] producerMs = {0};
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            ex.submit(() -> {
                for (int i = 0; i < ITEMS; i++) {
                    try { q.put(i); } catch (InterruptedException e) { return; }
                    peak[0] = Math.max(peak[0], q.size());
                }
                producerMs[0] = (System.nanoTime() - t0) / 1_000_000;
            });
            ex.submit(() -> {
                for (int n = 0; n < ITEMS; n++) {
                    try { q.take(); } catch (InterruptedException e) { return; }
                    sleep(1);
                }
            });
        }
        System.out.printf("  %-38s 생산자 %4d ms · 소비자 %4d ms | 처리 %4d · 버림 %3d | 쌓인 최대 %4d개%n",
                "가상 스레드 + 블로킹 큐 16칸(put)", producerMs[0], (System.nanoTime() - t0) / 1_000_000, ITEMS, 0, peak[0]);
    }

    // ---------- ② 같은 일, 세 가지 방식: 요청마다 서비스 3개(각 30ms)를 불러 합치기, 요청 1000개 동시 ----------

    static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "timer");
        t.setDaemon(true);
        return t;
    });

    /** 논블로킹 '가짜 서비스': 스레드를 막지 않고 30ms 뒤에 결과를 채워요(네트워크 I/O 완료 알림 흉내). */
    static CompletableFuture<Integer> callAsync(int v) {
        CompletableFuture<Integer> f = new CompletableFuture<>();
        TIMER.schedule(() -> f.complete(v), 30, TimeUnit.MILLISECONDS);
        return f;
    }

    /** 블로킹 '가짜 서비스': 호출한 스레드가 30ms 동안 기다려요. */
    static int callBlocking(int v) {
        sleep(30);
        return v;
    }

    static void sameWorkThreeWays() throws Exception {
        System.out.println("② 요청 1000개 × 서비스 3개(각 30ms) 호출 후 합치기");
        int n = 1000;
        measure("콜백 조합(CompletableFuture, 논블로킹)", () -> {
            List<CompletableFuture<Integer>> all = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                all.add(callAsync(1).thenCombine(callAsync(2), Integer::sum).thenCombine(callAsync(3), Integer::sum));
            }
            return CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).thenApply(x -> all.stream().mapToInt(CompletableFuture::join).sum()).join();
        });
        measure("가상 스레드, 순서대로 블로킹 호출", () -> {
            try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
                List<java.util.concurrent.Future<Integer>> fs = new ArrayList<>();
                for (int i = 0; i < n; i++) fs.add(ex.submit(() -> callBlocking(1) + callBlocking(2) + callBlocking(3)));
                int sum = 0;
                for (var f : fs) sum += f.get();
                return sum;
            }
        });
        measure("가상 스레드, 세 호출을 동시에(fork)", () -> {
            try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
                List<java.util.concurrent.Future<Integer>> fs = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    fs.add(ex.submit(() -> {
                        var a = ex.submit(() -> callBlocking(1));
                        var b = ex.submit(() -> callBlocking(2));
                        var c = ex.submit(() -> callBlocking(3));
                        return a.get() + b.get() + c.get();
                    }));
                }
                int sum = 0;
                for (var f : fs) sum += f.get();
                return sum;
            }
        });
        measure("플랫폼 스레드 풀 200, 순서대로 블로킹", () -> {
            try (ExecutorService ex = Executors.newFixedThreadPool(200)) {
                List<java.util.concurrent.Future<Integer>> fs = new ArrayList<>();
                for (int i = 0; i < n; i++) fs.add(ex.submit(() -> callBlocking(1) + callBlocking(2) + callBlocking(3)));
                int sum = 0;
                for (var f : fs) sum += f.get();
                return sum;
            }
        });
        System.out.println();
    }

    interface Work { int run() throws Exception; }

    static void measure(String label, Work w) throws Exception {
        var mx = ManagementFactory.getThreadMXBean();
        for (int waited = 0; mx.getThreadCount() > 16 && waited < 5000; waited += 20) Thread.sleep(20);
        mx.resetPeakThreadCount();
        long t0 = System.nanoTime();
        int sum = w.run();
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.printf("  %-34s %5d ms | 합계 검산 %d | OS 스레드 최고 %4d개%n", label, ms, sum, mx.getPeakThreadCount());
    }

    // ---------- ③ 예외가 나면 스택 트레이스에 무엇이 남나 ----------

    static void stackTraces() throws Exception {
        System.out.println("③ 서비스가 예외를 던지면 — 스택 트레이스의 위쪽 프레임(우리 코드 메서드만 표시)");
        CompletableFuture<Integer> f = callAsync(1).thenApply(v -> { throw new IllegalStateException("재고 서비스 오류"); });
        try {
            handleReactive(f);
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            System.out.println("  콜백 조합: " + frames(cause) + " | 전체 프레임 " + cause.getStackTrace().length + "개");
        }
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            var r = ex.submit(() -> handleBlocking());
            try {
                r.get();
            } catch (java.util.concurrent.ExecutionException e) {
                System.out.println("  가상 스레드: " + frames(e.getCause()) + " | 전체 프레임 " + e.getCause().getStackTrace().length + "개");
            }
        }
    }

    static int handleReactive(CompletableFuture<Integer> f) {
        return f.join();
    }

    static int handleBlocking() {
        return checkout();
    }

    static int checkout() {
        return reserveStock();
    }

    static int reserveStock() {
        callBlocking(1);
        throw new IllegalStateException("재고 서비스 오류");
    }

    static String frames(Throwable t) {
        return Arrays.stream(t.getStackTrace()).filter(s -> s.getClassName().startsWith("ReactiveLab"))
                .map(s -> s.getMethodName().replaceAll("lambda\\$(\\w+)\\$\\d+", "람다(in $1)")).toList().toString();
    }

    static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
