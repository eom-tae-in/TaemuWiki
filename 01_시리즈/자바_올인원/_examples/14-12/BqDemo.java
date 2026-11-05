import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

/**
 * 14-12 BlockingQueue와 생산자-소비자.
 *   java BqDemo      → ①~⑧ 전부
 */
public class BqDemo {
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    static long ms(long t0) { return (System.nanoTime() - t0) / 1_000_000; }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        methods();
        backpressure();
        throughput();
        poisonPill();
        synchronous();
        priorityAndDelay();
        drain();
        shutdownByInterrupt();
    }

    // ───────────── ① 네 가지 메서드 묶음 ─────────────
    static String timed(Callable<Object> c) {
        long t0 = System.nanoTime();
        try { Object r = c.call(); return r + " (" + ms(t0) + " ms)"; }
        catch (Exception e) { return e.getClass().getSimpleName() + " (" + ms(t0) + " ms)"; }
    }
    static void methods() throws Exception {
        System.out.println("① 가득 찬 큐 / 빈 큐에서 메서드 묶음별 반응 — ArrayBlockingQueue(2)");
        ArrayBlockingQueue<Integer> full = new ArrayBlockingQueue<>(2, false, List.of(1, 2));
        System.out.println("   가득 참 → add(3): " + timed(() -> full.add(3)));
        System.out.println("   가득 참 → offer(3): " + timed(() -> full.offer(3)));
        System.out.println("   가득 참 → offer(3, 200 ms): " + timed(() -> full.offer(3, 200, TimeUnit.MILLISECONDS)));
        Thread t = new Thread(() -> { try { full.put(3); } catch (InterruptedException e) { } });
        t.start(); sleep(200);
        System.out.println("   가득 참 → put(3): 200 ms 뒤에도 스레드 상태 " + t.getState() + " (자리가 날 때까지 기다림)");
        full.take(); t.join();
        ArrayBlockingQueue<Integer> empty = new ArrayBlockingQueue<>(2);
        System.out.println("   빈 큐 → remove(): " + timed(empty::remove));
        System.out.println("   빈 큐 → poll(): " + timed(empty::poll));
        System.out.println("   빈 큐 → poll(200 ms): " + timed(() -> empty.poll(200, TimeUnit.MILLISECONDS)));
        System.out.println("   빈 큐 → element(): " + timed(empty::element) + " · peek(): " + timed(empty::peek));
        Thread t2 = new Thread(() -> { try { empty.take(); } catch (InterruptedException e) { } });
        t2.start(); sleep(200);
        System.out.println("   빈 큐 → take(): 200 ms 뒤에도 스레드 상태 " + t2.getState());
        empty.put(9); t2.join();
        try { empty.offer(null); } catch (NullPointerException e) { System.out.println("   offer(null) → NullPointerException (null은 '없음' 신호라 못 넣음)"); }
    }

    // ───────────── ② 역압: 크기 제한이 있을 때 vs 없을 때 ─────────────
    static void backpressure() throws Exception {
        System.out.println("② 생산자는 0.1 ms마다, 소비자는 1 ms마다 하나 — 2초 동안");
        for (int kind = 0; kind < 2; kind++) {
            BlockingQueue<byte[]> q = kind == 0 ? new ArrayBlockingQueue<>(100) : new LinkedBlockingQueue<>();
            AtomicBoolean stop = new AtomicBoolean();
            AtomicLong produced = new AtomicLong(), consumed = new AtomicLong(), maxSize = new AtomicLong();
            Thread prod = new Thread(() -> {
                try {
                    while (!stop.get()) {
                        q.put(new byte[1024]);
                        produced.incrementAndGet();
                        maxSize.accumulateAndGet(q.size(), Math::max);
                        long t = System.nanoTime(); while (System.nanoTime() - t < 100_000) Thread.onSpinWait();
                    }
                } catch (InterruptedException e) { }
            });
            Thread cons = new Thread(() -> {
                try { while (!stop.get() || !q.isEmpty()) { if (q.poll(10, TimeUnit.MILLISECONDS) != null) { consumed.incrementAndGet(); Thread.sleep(1); } else if (stop.get()) break; } }
                catch (InterruptedException e) { }
            });
            prod.start(); cons.start();
            Thread.sleep(2000);
            long sizeAtStop = q.size();
            stop.set(true);
            prod.join(); cons.interrupt(); cons.join();
            System.out.printf("   %-34s 생산 %,6d · 소비 %,5d · 2초 시점 큐 %,6d개(≈ %,d KiB) · 최대 %,d%n",
                    kind == 0 ? "ArrayBlockingQueue(100) — 제한 있음" : "LinkedBlockingQueue() — 제한 없음",
                    produced.get(), consumed.get(), sizeAtStop, sizeAtStop, maxSize.get());
        }
    }

    // ───────────── ③ 처리량 ─────────────
    static long passItems(BlockingQueue<Integer> q, int producers, int consumers, int total) throws Exception {
        int per = total / producers;
        int perC = total / consumers;
        Thread[] ts = new Thread[producers + consumers];
        AtomicLong sum = new AtomicLong();
        for (int p = 0; p < producers; p++) ts[p] = new Thread(() -> { try { for (int i = 0; i < per; i++) q.put(1); } catch (InterruptedException e) { } });
        for (int c = 0; c < consumers; c++) ts[producers + c] = new Thread(() -> { try { long s = 0; for (int i = 0; i < perC; i++) s += q.take(); sum.addAndGet(s); } catch (InterruptedException e) { } });
        long t0 = System.nanoTime();
        for (Thread t : ts) t.start();
        for (Thread t : ts) t.join();
        if (sum.get() != total) throw new AssertionError(sum.get());
        return ms(t0);
    }
    static void throughput() throws Exception {
        System.out.println("③ 100만 개 넘기기 — put/take, 3번 중 가장 빠른 값(ms)");
        Map<String, Supplier<BlockingQueue<Integer>>> qs = new LinkedHashMap<>();
        qs.put("ArrayBlockingQueue(1024)", () -> new ArrayBlockingQueue<>(1024));
        qs.put("LinkedBlockingQueue(1024)", () -> new LinkedBlockingQueue<>(1024));
        qs.put("LinkedTransferQueue (무제한)", LinkedTransferQueue::new);
        qs.put("SynchronousQueue (0칸)", SynchronousQueue::new);
        System.out.println("   큐                              | 1생산·1소비 | 4생산·4소비");
        for (int warm = 0; warm < 2; warm++) for (var e : qs.entrySet()) {
            long b1 = Long.MAX_VALUE, b4 = Long.MAX_VALUE;
            for (int r = 0; r < 3; r++) {
                b1 = Math.min(b1, passItems(e.getValue().get(), 1, 1, 1_000_000));
                b4 = Math.min(b4, passItems(e.getValue().get(), 4, 4, 1_000_000));
            }
            if (warm == 1) System.out.printf("   %-32s| %,10d | %,10d%n", e.getKey(), b1, b4);
        }
    }

    // ───────────── ④ 독약(poison pill)으로 끝내기 ─────────────
    record Job(int id) { static final Job POISON = new Job(-1); }
    static void poisonPill() throws Exception {
        System.out.println("④ 소비자 3명을 깔끔하게 끝내기 — 독약을 소비자 수만큼");
        BlockingQueue<Job> q = new ArrayBlockingQueue<>(16);
        AtomicInteger done = new AtomicInteger();
        List<String> exits = Collections.synchronizedList(new ArrayList<>());
        Thread[] cs = new Thread[3];
        for (int c = 0; c < 3; c++) {
            final int me = c;
            cs[c] = new Thread(() -> {
                try {
                    int mine = 0;
                    while (true) {
                        Job j = q.take();
                        if (j == Job.POISON) break;
                        mine++; done.incrementAndGet();
                    }
                    exits.add("소비자" + me + ":" + mine + "개");
                } catch (InterruptedException e) { }
            });
            cs[c].start();
        }
        for (int i = 0; i < 1000; i++) q.put(new Job(i));
        for (int c = 0; c < 3; c++) q.put(Job.POISON);
        for (Thread t : cs) t.join(2000);
        Collections.sort(exits);
        System.out.println("   일 1,000개 + 독약 3개 → 처리 " + done.get() + "개 · 종료 " + exits + " · 남은 큐 " + q.size());
        BlockingQueue<Job> q2 = new ArrayBlockingQueue<>(16);
        Thread[] cs2 = new Thread[3];
        for (int c = 0; c < 3; c++) { cs2[c] = new Thread(() -> { try { while (q2.take() != Job.POISON) { } } catch (InterruptedException e) { } }); cs2[c].start(); }
        q2.put(Job.POISON);
        sleep(200);
        long alive = Arrays.stream(cs2).filter(Thread::isAlive).count();
        System.out.println("   독약을 1개만 넣으면 → 200 ms 뒤에도 살아 있는 소비자 " + alive + "명 (take()에서 영원히 기다림)");
        for (Thread t : cs2) t.interrupt();
    }

    // ───────────── ⑤ SynchronousQueue ─────────────
    static void synchronous() throws Exception {
        System.out.println("⑤ SynchronousQueue — 칸이 0개, 손에서 손으로");
        SynchronousQueue<String> q = new SynchronousQueue<>();
        System.out.println("   받는 사람 없이 offer(\"x\") → " + q.offer("x") + " · size() " + q.size() + " · peek() " + q.peek());
        long t0 = System.nanoTime();
        Thread taker = new Thread(() -> { sleep(300); try { q.take(); } catch (InterruptedException e) { } });
        taker.start();
        q.put("y");
        System.out.println("   put(\"y\")는 받는 스레드가 take()할 때까지 기다림 → " + ms(t0) + " ms 뒤 돌아옴");
        taker.join();
        LinkedTransferQueue<String> lq = new LinkedTransferQueue<>();
        t0 = System.nanoTime();
        Thread t2 = new Thread(() -> { try { sleep(200); lq.take(); sleep(200); lq.take(); } catch (InterruptedException e) { } });
        t2.start();
        lq.put("a");
        long putMs = ms(t0);
        lq.transfer("b");
        System.out.println("   LinkedTransferQueue(소비자는 200 ms·400 ms에 take): put(\"a\")는 " + putMs + " ms 만에 돌아옴(넣고 끝) · transfer(\"b\")는 " + ms(t0) + " ms 뒤(누가 가져갈 때까지)");
        t2.join();
    }

    // ───────────── ⑥ 우선순위와 지연 ─────────────
    record Task(String name, int prio) implements Comparable<Task> { public int compareTo(Task o) { return Integer.compare(prio, o.prio); } }
    record Delayed1(String name, long at) implements Delayed {
        public long getDelay(TimeUnit u) { return u.convert(at - System.nanoTime(), TimeUnit.NANOSECONDS); }
        public int compareTo(Delayed o) { return Long.compare(at, ((Delayed1) o).at); }
    }
    static void priorityAndDelay() throws Exception {
        System.out.println("⑥ PriorityBlockingQueue와 DelayQueue");
        PriorityBlockingQueue<Task> pq = new PriorityBlockingQueue<>();
        for (Task t : List.of(new Task("보통", 5), new Task("긴급", 1), new Task("낮음", 9), new Task("높음", 3))) pq.put(t);
        List<String> order = new ArrayList<>();
        while (!pq.isEmpty()) order.add(pq.take().name());
        System.out.println("   넣은 순서 보통·긴급·낮음·높음 → 꺼낸 순서 " + order + " · toString은 정렬 아님: (힙 배열 순서)");
        DelayQueue<Delayed1> dq = new DelayQueue<>();
        long base = System.nanoTime();
        dq.put(new Delayed1("300ms", base + 300_000_000)); dq.put(new Delayed1("100ms", base + 100_000_000)); dq.put(new Delayed1("200ms", base + 200_000_000));
        System.out.println("   DelayQueue: 바로 poll() → " + dq.poll() + " (아직 아무도 안 익음)");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 3; i++) { Delayed1 d = dq.take(); sb.append(d.name()).append("@").append((System.nanoTime() - base) / 1_000_000).append("ms "); }
        System.out.println("   take() 세 번 → " + sb.toString().trim());
    }

    // ───────────── ⑦ drainTo ─────────────
    static void drain() throws Exception {
        System.out.println("⑦ 소비자가 하나씩 take() vs drainTo로 묶어 가져가기 — 1생산·1소비, 200만 개 (3번 중 가장 빠른 값)");
        for (int kind = 0; kind < 2; kind++) {
            long best = Long.MAX_VALUE; long batches = 0;
            for (int r = 0; r < 3; r++) {
                ArrayBlockingQueue<Integer> q = new ArrayBlockingQueue<>(1024);
                final int k = kind;
                AtomicLong got = new AtomicLong(), nb = new AtomicLong();
                Thread p = new Thread(() -> { try { for (int i = 0; i < 2_000_000; i++) q.put(1); } catch (InterruptedException e) { } });
                Thread c = new Thread(() -> {
                    try {
                        List<Integer> buf = new ArrayList<>(256);
                        long n = 0;
                        while (n < 2_000_000) {
                            if (k == 0) { q.take(); n++; }
                            else { buf.add(q.take()); q.drainTo(buf, 255); n += buf.size(); buf.clear(); nb.incrementAndGet(); }
                        }
                        got.set(n);
                    } catch (InterruptedException e) { }
                });
                long t0 = System.nanoTime(); p.start(); c.start(); p.join(); c.join();
                best = Math.min(best, ms(t0)); batches = nb.get();
            }
            System.out.printf("   %-40s %,5d ms%s%n", kind == 0 ? "take() 하나씩" : "take() 하나 + drainTo(buf, 255)", best,
                    kind == 1 ? String.format(" (한 번에 평균 %.1f개)", 2_000_000.0 / batches) : "");
        }
    }

    // ───────────── ⑧ 인터럽트로 끝내기 ─────────────
    static void shutdownByInterrupt() throws Exception {
        System.out.println("⑧ ExecutorService.shutdownNow()로 take() 중인 소비자 끝내기");
        BlockingQueue<Integer> q = new LinkedBlockingQueue<>();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        AtomicInteger interrupted = new AtomicInteger();
        for (int i = 0; i < 2; i++) pool.submit(() -> { try { while (true) q.take(); } catch (InterruptedException e) { interrupted.incrementAndGet(); } });
        sleep(100);
        long t0 = System.nanoTime();
        List<Runnable> never = pool.shutdownNow();
        boolean ok = pool.awaitTermination(1, TimeUnit.SECONDS);
        System.out.println("   shutdownNow → " + ms(t0) + " ms 만에 종료 " + ok + " · InterruptedException으로 빠져나온 소비자 " + interrupted.get() + "명 · 실행 못 한 작업 " + never.size());
    }
}
