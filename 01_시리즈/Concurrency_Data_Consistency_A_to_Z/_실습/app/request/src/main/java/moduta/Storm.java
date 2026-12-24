package moduta;

import static moduta.Each.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.IntUnaryOperator;

/** 서버가 1초 동안 멈췄다가 살아나요. 손님 300명이 다시 부르는 방법만 바꿔 봐요. */
class Storm {
    static final int CLIENTS = 300, CAPACITY = 5, WORK_MS = 10, DOWN_MS = 1000;

    // #region waits
    static int fixed(int failed)   { return 100; }
    static int doubled(int failed) { return 100 << Math.min(failed - 1, 4); }
    static int jittered(int failed) {                  // 0초부터 그 값까지 아무 데나
        return ThreadLocalRandom.current().nextInt(doubled(failed) + 1);
    }
    // #endregion

    static void run(String name, IntUnaryOperator wait) throws Exception {
        var room = new Semaphore(CAPACITY); var calls = new AtomicInteger(); var buckets = new AtomicIntegerArray(200);
        var gate = new CountDownLatch(1); long[] start = new long[1]; var done = new ArrayList<Future<Integer>>();
        try (var clients = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < CLIENTS; i++) done.add(clients.submit(() -> {
                gate.await();
                for (int failed = 1; ; failed++) {
                    int now = (int) ((System.nanoTime() - start[0]) / 1_000_000);
                    calls.incrementAndGet(); buckets.incrementAndGet(Math.min(199, now / 100));
                    if (now >= DOWN_MS && room.tryAcquire()) {             // 자리가 있으면 10ms 일하고 성공
                        try { Thread.sleep(WORK_MS); } finally { room.release(); }
                        return (int) ((System.nanoTime() - start[0]) / 1_000_000);
                    }
                    Thread.sleep(wait.applyAsInt(failed));                 // 멈췄거나 자리가 없으면 바로 거절당해요
                }
            }));
            start[0] = System.nanoTime(); gate.countDown();
        }
        var ends = new ArrayList<Integer>(); for (var f : done) ends.add(f.get()); Collections.sort(ends);
        var row = new StringBuilder(); for (int i = 0; i < 40; i++) row.append(buckets.get(i)).append(' ');
        say("%s: 모두 %d번 부름, 모두 성공하기까지 살아난 뒤 %.1f초", name, calls.get(), (ends.getLast() - DOWN_MS) / 1000.0);
        say("  처음 4초, 0.1초마다 부른 수: %s", row.toString().strip());
    }
    public static void main(String[] args) throws Exception {
        run("늘 0.1초 쉼", Storm::fixed); run("쉬는 시간을 두 배씩", Storm::doubled); run("두 배씩, 조금씩 다르게", Storm::jittered);
        System.exit(0);
    }
}
