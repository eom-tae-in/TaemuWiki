import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.Flow.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

/**
 * 14-19 리액티브 스트림과 Flow API.
 *   java FlowDemo      → ①~⑥ 전부
 */
public class FlowDemo {
    static long t0;
    static long now() { return (System.nanoTime() - t0) / 1_000_000; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개 · Flow.defaultBufferSize()=" + Flow.defaultBufferSize());
        backpressure();
        demand();
        dropping();
        slowest();
        processor();
        errors();
    }

    /** 1 ms씩 걸려 처리하고, n개씩 요청하는 구독자 */
    static final class SlowSubscriber<T> implements Subscriber<T> {
        final long batch, workMs; final String name;
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicLong received = new AtomicLong();
        volatile long maxOutstanding;
        Subscription sub; long outstanding;
        SlowSubscriber(String name, long batch, long workMs) { this.name = name; this.batch = batch; this.workMs = workMs; }
        @Override public void onSubscribe(Subscription s) { sub = s; outstanding = batch; s.request(batch); }
        @Override public void onNext(T item) {
            received.incrementAndGet();
            if (workMs > 0) sleep(workMs);
            if (--outstanding == 0) { outstanding = batch; sub.request(batch); }
        }
        @Override public void onError(Throwable t) { System.out.println("   " + name + ".onError: " + t); done.countDown(); }
        @Override public void onComplete() { done.countDown(); }
    }

    // ───────────── ① 역압: 버퍼가 차면 submit이 기다려요 ─────────────
    static void backpressure() throws Exception {
        System.out.println("① SubmissionPublisher(버퍼 32) → 1 ms씩 처리하는 구독자, 500개를 submit");
        t0 = System.nanoTime();
        try (SubmissionPublisher<Integer> pub = new SubmissionPublisher<>(ForkJoinPool.commonPool(), 32)) {
            SlowSubscriber<Integer> s = new SlowSubscriber<>("느린 구독자", 1, 1);
            pub.subscribe(s);
            List<String> marks = new ArrayList<>();
            for (int i = 1; i <= 500; i++) {
                pub.submit(i);
                if (i == 32 || i == 33 || i == 100 || i == 500) marks.add(i + "번째 submit 끝 " + now() + " ms");
            }
            System.out.println("   " + String.join(" · ", marks));
            pub.close();
            s.done.await();
            System.out.println("   구독자 받은 수 " + s.received.get() + " · 모두 처리 " + now() + " ms — 생산자가 처리 속도(약 1 ms/개)에 맞춰 늦춰졌어요");
        }
    }

    // ───────────── ② 요청(request)이 흐름을 정해요 ─────────────
    static void demand() throws Exception {
        System.out.println("② 구독자가 request(n)으로 요청한 만큼만 onNext가 와요");
        try (SubmissionPublisher<Integer> pub = new SubmissionPublisher<>()) {
            List<String> log = Collections.synchronizedList(new ArrayList<>());
            AtomicReference<Subscription> ref = new AtomicReference<>();
            CountDownLatch subscribed = new CountDownLatch(1);
            pub.subscribe(new Subscriber<>() {
                public void onSubscribe(Subscription s) { ref.set(s); log.add("onSubscribe"); subscribed.countDown(); }
                public void onNext(Integer x) { log.add("onNext(" + x + ")"); }
                public void onError(Throwable t) { log.add("onError"); }
                public void onComplete() { log.add("onComplete"); }
            });
            subscribed.await();
            for (int i = 1; i <= 5; i++) pub.submit(i);
            sleep(100);
            log.add("[100 ms: 요청 0 → 아무것도 안 옴, 대기 " + pub.estimateMaximumLag() + "개]");
            ref.get().request(2); sleep(100);
            log.add("[request(2) 뒤]");
            ref.get().request(10); sleep(100);
            pub.close(); sleep(100);
            System.out.println("   " + String.join(" → ", log));
        }
    }

    // ───────────── ③ 기다리지 않고 버리기: offer ─────────────
    static void dropping() throws Exception {
        System.out.println("③ submit 대신 offer(시간 제한 0, 버림 처리기) — 생산자는 절대 안 기다림");
        t0 = System.nanoTime();
        AtomicInteger dropped = new AtomicInteger();
        try (SubmissionPublisher<Integer> pub = new SubmissionPublisher<>(ForkJoinPool.commonPool(), 32)) {
            SlowSubscriber<Integer> s = new SlowSubscriber<>("느린 구독자", 1, 1);
            pub.subscribe(s);
            for (int i = 1; i <= 500; i++) pub.offer(i, 0, TimeUnit.MILLISECONDS, (sub, item) -> { dropped.incrementAndGet(); return false; });
            long produced = now();
            pub.close();
            s.done.await();
            System.out.println("   500개 offer 끝 " + produced + " ms · 버려짐 " + dropped.get() + "개 · 구독자 받은 수 " + s.received.get() + " · 모두 처리 " + now() + " ms");
        }
    }

    // ───────────── ④ 가장 느린 구독자가 속도를 정해요 ─────────────
    static void slowest() throws Exception {
        System.out.println("④ 구독자 둘(빠름: 0 ms, 느림: 2 ms), 버퍼 32, 300개 submit");
        t0 = System.nanoTime();
        try (SubmissionPublisher<Integer> pub = new SubmissionPublisher<>(ForkJoinPool.commonPool(), 32)) {
            SlowSubscriber<Integer> fast = new SlowSubscriber<>("빠름", 1, 0), slow = new SlowSubscriber<>("느림", 1, 2);
            pub.subscribe(fast); pub.subscribe(slow);
            long[] fastAt150 = new long[1];
            for (int i = 1; i <= 300; i++) { pub.submit(i); if (i == 150) fastAt150[0] = fast.received.get(); }
            long submitted = now();
            System.out.println("   submit 300개 끝 " + submitted + " ms · 150번째 submit 시점에 빠른 구독자가 받은 수 " + fastAt150[0] + " · 최대 지연(estimateMaximumLag) " + pub.estimateMaximumLag());
            pub.close();
            fast.done.await(); slow.done.await();
            System.out.println("   빠른 구독자도 느린 구독자 속도(약 2 ms/개)로 끌려갔어요 — 생산자가 느린 쪽 버퍼에서 막히니까요");
        }
    }

    // ───────────── ⑤ Processor: 중간 단계 ─────────────
    static final class MapProcessor<T, R> extends SubmissionPublisher<R> implements Processor<T, R> {
        final Function<T, R> fn; Subscription up;
        MapProcessor(Function<T, R> fn) { super(ForkJoinPool.commonPool(), 32); this.fn = fn; }
        public void onSubscribe(Subscription s) { up = s; s.request(1); }
        public void onNext(T item) { submit(fn.apply(item)); up.request(1); }      // 아래가 막히면 submit이 기다리고 → 위에 요청도 늦어짐
        public void onError(Throwable t) { closeExceptionally(t); }
        public void onComplete() { close(); }
    }
    static void processor() throws Exception {
        System.out.println("⑤ 발행자 → Processor(×10) → Processor(문자열) → 구독자");
        List<String> got = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(1);
        try (SubmissionPublisher<Integer> pub = new SubmissionPublisher<>()) {
            MapProcessor<Integer, Integer> times10 = new MapProcessor<>(x -> x * 10);
            MapProcessor<Integer, String> toStr = new MapProcessor<>(x -> "<" + x + ">");
            pub.subscribe(times10); times10.subscribe(toStr);
            toStr.subscribe(new Subscriber<>() {
                Subscription s;
                public void onSubscribe(Subscription s) { this.s = s; s.request(Long.MAX_VALUE); }
                public void onNext(String x) { got.add(x); }
                public void onError(Throwable t) { done.countDown(); }
                public void onComplete() { done.countDown(); }
            });
            for (int i = 1; i <= 5; i++) pub.submit(i);
        }
        done.await(2, TimeUnit.SECONDS);
        System.out.println("   " + got + " (순서 보장)");
    }

    // ───────────── ⑥ 오류 ─────────────
    static void errors() throws Exception {
        System.out.println("⑥ 오류 신호");
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(2);
        try (SubmissionPublisher<Integer> pub = new SubmissionPublisher<>()) {
            pub.subscribe(new Subscriber<>() {
                public void onSubscribe(Subscription s) { s.request(Long.MAX_VALUE); }
                public void onNext(Integer x) { if (x == 3) throw new IllegalStateException("구독자 A가 3에서 터짐"); log.add("A:" + x); }
                public void onError(Throwable t) { log.add("A.onError(" + t.getClass().getSimpleName() + ")"); done.countDown(); }
                public void onComplete() { log.add("A.onComplete"); done.countDown(); }
            });
            pub.subscribe(new Subscriber<>() {
                public void onSubscribe(Subscription s) { s.request(Long.MAX_VALUE); }
                public void onNext(Integer x) { log.add("B:" + x); }
                public void onError(Throwable t) { log.add("B.onError(" + t.getMessage() + ")"); done.countDown(); }
                public void onComplete() { log.add("B.onComplete"); done.countDown(); }
            });
            for (int i = 1; i <= 5; i++) pub.submit(i);
            sleep(100);
            log.add("구독자 수 " + pub.getNumberOfSubscribers());
            pub.closeExceptionally(new RuntimeException("발행자 종료"));
            done.await(2, TimeUnit.SECONDS);
        }
        List<String> a = log.stream().filter(s -> s.startsWith("A")).toList(), b = log.stream().filter(s -> s.startsWith("B")).toList();
        System.out.println("   구독자 A: " + a);
        System.out.println("   구독자 B: " + b);
        System.out.println("   " + log.stream().filter(s -> s.startsWith("구독자")).findFirst().orElse(""));
    }
}
