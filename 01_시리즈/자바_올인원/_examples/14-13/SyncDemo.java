import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 14-13 동기화 도구 — CountDownLatch · CyclicBarrier · Semaphore · Phaser · Exchanger.
 *   java SyncDemo      → ①~⑦ 전부
 */
public class SyncDemo {
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    static long ms(long t0) { return (System.nanoTime() - t0) / 1_000_000; }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        latch();
        barrier();
        brokenBarrier();
        semaphore();
        phaser();
        exchanger();
        rounds();
    }

    // ───────────── ① CountDownLatch ─────────────
    static void latch() throws Exception {
        System.out.println("① CountDownLatch — 출발 신호(1)와 완료 대기(N)");
        for (int kind = 0; kind < 2; kind++) {
            int n = 8;
            CountDownLatch startGate = new CountDownLatch(1), endGate = new CountDownLatch(n);
            long[] started = new long[n];
            for (int i = 0; i < n; i++) {
                final int me = i; final int k = kind;
                new Thread(() -> {
                    try { if (k == 1) startGate.await(); } catch (InterruptedException e) { return; }
                    started[me] = System.nanoTime();
                    endGate.countDown();
                }).start();
            }
            sleep(50);
            long t0 = System.nanoTime();
            startGate.countDown();
            endGate.await();
            long min = Arrays.stream(started).min().getAsLong(), max = Arrays.stream(started).max().getAsLong();
            System.out.printf("   %-30s 8개 스레드의 시작 시각 폭 %,8.0f μs%n", kind == 0 ? "출발 신호 없이 만들자마자 시작" : "startGate.await() 뒤 동시에 출발", (max - min) / 1e3);
        }
        CountDownLatch l = new CountDownLatch(2);
        l.countDown(); l.countDown(); l.countDown();
        long t0 = System.nanoTime();
        boolean ok = l.await(1, TimeUnit.SECONDS);
        System.out.println("   countDown()을 3번(카운트 2) → getCount " + l.getCount() + " · await() → " + ok + " " + ms(t0) + " ms (0 아래로 안 내려가고, 한번 열리면 영원히 열림 — 재사용 불가)");
    }

    // ───────────── ② CyclicBarrier ─────────────
    static void barrier() throws Exception {
        System.out.println("② CyclicBarrier(3) — 3명이 모일 때마다 다음 라운드, 3라운드");
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger round = new AtomicInteger();
        CyclicBarrier cb = new CyclicBarrier(3, () -> log.add("   라운드 " + round.incrementAndGet() + " 완료 → 장벽 동작 실행 스레드: " + Thread.currentThread().getName()));
        Thread[] ts = new Thread[3];
        for (int i = 0; i < 3; i++) {
            final int me = i;
            ts[i] = new Thread(() -> {
                try {
                    for (int r = 0; r < 3; r++) {
                        sleep(20 + ((me * 7 + r * 13) % 3) * 30);          // 라운드마다 늦게 오는 사람이 다름
                        int arrival = cb.await();                            // 남은 도착 순번(마지막 도착 = 0)
                        if (arrival == 0) log.add("   (" + Thread.currentThread().getName() + "가 마지막으로 도착)");
                    }
                } catch (Exception e) { log.add("   " + e); }
            }, "W" + i);
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        log.forEach(System.out::println);
    }

    static void brokenBarrier() throws Exception {
        System.out.println("   한 명이 시간 초과로 포기하면?");
        CyclicBarrier cb = new CyclicBarrier(3);
        List<String> out = Collections.synchronizedList(new ArrayList<>());
        Thread a = new Thread(() -> { try { cb.await(); } catch (Exception e) { out.add("A: " + e.getClass().getSimpleName()); } });
        Thread b = new Thread(() -> { try { cb.await(100, TimeUnit.MILLISECONDS); } catch (Exception e) { out.add("B(100 ms 시간 제한): " + e.getClass().getSimpleName()); } });
        a.start(); b.start(); a.join(); b.join();
        Collections.sort(out);
        System.out.println("   3명 중 2명만 옴 → " + out + " · isBroken=" + cb.isBroken());
        String late;
        try { cb.await(); late = "통과"; } catch (BrokenBarrierException e) { late = "BrokenBarrierException(바로)"; }
        cb.reset();
        System.out.println("   깨진 뒤 새로 온 사람 → " + late + " · reset() 후 isBroken=" + cb.isBroken());
    }

    // ───────────── ③ Semaphore ─────────────
    static void semaphore() throws Exception {
        System.out.println("③ Semaphore(3) — 100 ms짜리 일 10개를 스레드 10개가 동시에");
        for (int kind = 0; kind < 2; kind++) {
            Semaphore sem = new Semaphore(3);
            AtomicInteger inside = new AtomicInteger(), maxInside = new AtomicInteger();
            Thread[] ts = new Thread[10];
            final int k = kind;
            long t0 = System.nanoTime();
            for (int i = 0; i < 10; i++) {
                ts[i] = new Thread(() -> {
                    try {
                        if (k == 1) sem.acquire();
                        try { maxInside.accumulateAndGet(inside.incrementAndGet(), Math::max); sleep(100); inside.decrementAndGet(); }
                        finally { if (k == 1) sem.release(); }
                    } catch (InterruptedException e) { }
                });
                ts[i].start();
            }
            for (Thread t : ts) t.join();
            System.out.printf("   %-24s 동시에 안에 있던 최대 수 %2d · 전체 %,4d ms%n", kind == 0 ? "제한 없음" : "acquire/release로 3개 제한", maxInside.get(), ms(t0));
        }
        Semaphore s = new Semaphore(3);
        s.release();
        System.out.println("   acquire 없이 release() → availablePermits " + s.availablePermits() + " (주인이 없어서 '허가가 늘어남' — 실수로 release를 두 번 하면 제한이 풀림)");
        Semaphore t = new Semaphore(0);
        long t0 = System.nanoTime();
        boolean got = t.tryAcquire(150, TimeUnit.MILLISECONDS);
        System.out.println("   Semaphore(0).tryAcquire(150 ms) → " + got + " " + ms(t0) + " ms · 다른 스레드가 release하면 신호로도 쓸 수 있어요");
    }

    // ───────────── ④ Phaser ─────────────
    static void phaser() throws Exception {
        System.out.println("④ Phaser — 참가자가 도중에 들어오고 나가는 단계별 장벽");
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        Phaser ph = new Phaser(1) {        // main이 1명으로 등록
            @Override protected boolean onAdvance(int phase, int parties) {
                log.add("   단계 " + phase + " 끝 (등록 " + parties + "명)");
                return phase >= 2 || parties == 0;      // 단계 2가 끝나면 종료
            }
        };
        Thread[] ts = new Thread[3];
        for (int i = 0; i < 3; i++) {
            ph.register();
            final int me = i;
            ts[i] = new Thread(() -> {
                ph.arriveAndAwaitAdvance();                         // 단계 0
                if (me == 2) { ph.arriveAndDeregister(); return; }  // W2는 단계 1에서 빠짐
                ph.arriveAndAwaitAdvance();                         // 단계 1
                ph.arriveAndAwaitAdvance();                         // 단계 2
            }, "W" + i);
            ts[i].start();
        }
        ph.arriveAndAwaitAdvance();     // 단계 0
        ph.arriveAndAwaitAdvance();     // 단계 1
        Thread late = new Thread(() -> { int p = ph.register(); log.add("   늦게 온 W3가 단계 " + p + "에 등록"); ph.arriveAndAwaitAdvance(); });
        late.start(); sleep(50);
        ph.arriveAndAwaitAdvance();     // 단계 2
        for (Thread t : ts) t.join();
        late.join();
        log.forEach(System.out::println);
        System.out.println("   isTerminated=" + ph.isTerminated() + " · getPhase()=" + ph.getPhase() + " (종료되면 음수)");
    }

    // ───────────── ⑤ Exchanger ─────────────
    static void exchanger() throws Exception {
        System.out.println("⑤ Exchanger — 채우는 스레드와 비우는 스레드가 버퍼를 맞바꿈 (이중 버퍼)");
        Exchanger<List<Integer>> ex = new Exchanger<>();
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        Thread filler = new Thread(() -> {
            List<Integer> buf = new ArrayList<>();
            try {
                for (int round = 0; round < 3; round++) {
                    for (int i = 0; i < 4; i++) buf.add(round * 10 + i);
                    log.add("   채움: " + buf + " → 교환");
                    buf = ex.exchange(buf);
                    log.add("   채움: 돌려받은 버퍼 " + buf + " (비어 있음)");
                }
            } catch (InterruptedException e) { }
        });
        Thread drainer = new Thread(() -> {
            List<Integer> buf = new ArrayList<>();
            try {
                for (int round = 0; round < 3; round++) {
                    buf = ex.exchange(buf);
                    log.add("   비움: 받은 버퍼 " + buf + " 처리 후 비움");
                    buf.clear();
                }
            } catch (InterruptedException e) { }
        });
        filler.start(); drainer.start(); filler.join(); drainer.join();
        log.stream().limit(6).forEach(System.out::println);
        long t0 = System.nanoTime();
        try { ex.exchange(List.of(), 100, TimeUnit.MILLISECONDS); } catch (TimeoutException e) { System.out.println("   상대 없이 exchange(100 ms) → TimeoutException " + ms(t0) + " ms"); }
    }

    // ───────────── ⑥ 라운드 비용 ─────────────
    static void rounds() throws Exception {
        System.out.println("⑥ 스레드 2개가 10만 라운드 동안 '둘 다 오면 다음' — 1라운드당 시간 (3번 중 가장 빠른 값)");
        for (int kind = 0; kind < 3; kind++) {
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 3; rep++) {
                final int k = kind;
                CyclicBarrier cb = new CyclicBarrier(2);
                Phaser ph = new Phaser(2);
                CountDownLatch[] ls = new CountDownLatch[100_001];
                if (k == 2) for (int i = 0; i < ls.length; i++) ls[i] = new CountDownLatch(2);
                Runnable r = () -> {
                    try {
                        for (int i = 0; i < 100_000; i++) {
                            if (k == 0) cb.await();
                            else if (k == 1) ph.arriveAndAwaitAdvance();
                            else { ls[i].countDown(); ls[i].await(); }
                        }
                    } catch (Exception e) { throw new RuntimeException(e); }
                };
                Thread x = new Thread(r), y = new Thread(r);
                long t0 = System.nanoTime(); x.start(); y.start(); x.join(); y.join();
                best = Math.min(best, System.nanoTime() - t0);
            }
            System.out.printf("   %-42s %.2f μs%n", kind == 0 ? "CyclicBarrier(2).await()" : kind == 1 ? "Phaser(2).arriveAndAwaitAdvance()" : "라운드마다 새 CountDownLatch(2) (재사용 불가라)", best / 1e3 / 100_000);
        }
    }
}
