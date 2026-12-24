package ch14;

import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;

import static lab.Lab.*;

/** 여럿이 같은 값을 한 번씩 고쳐요. 지켜보고 다시 하는 방법이 언제 힘들어지는지 봐요. */
public class Retry {
    enum Outcome { DONE, GAVE_UP }
    static final LongAdder tries = new LongAdder();

    // #region retry
    /** 지금 값을 읽고 판단해서 고쳐요. 그사이 바뀌었으면 읽기부터 다시 해요. */
    static Outcome addOne(RedisCommands<String, String> mine, String key,
                          int limit, long deadline) throws Exception {
        for (int n = 1; n <= limit && System.nanoTime() < deadline; n++) {
            tries.increment();
            mine.watch(key);
            int now = Integer.parseInt(mine.get(key));
            // 여기서 업무 규칙을 판단해요. 결제나 문자는 보내지 않아요
            mine.multi();
            mine.set(key, "" + (now + 1));
            if (!mine.exec().wasDiscarded()) return Outcome.DONE;
            long most = 1L << Math.min(n + 1, 6);                 // 4, 8, 16 … 64ms
            Thread.sleep(ThreadLocalRandom.current().nextLong(1, most));   // 저마다 다르게
        }
        return Outcome.GAVE_UP;
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            String key = "lab05:{A:S1}:left";
            lab.cmd().set(key, "0"); for (int i = 0; i < 2000; i++) addOne(lab.cmd(), key, 10, Long.MAX_VALUE);   // 몸풀기
            say("%6s %8s %10s %8s %10s", "동시에", "고친 수", "시도한 수", "포기", "걸린 시간");
            for (int workers : new int[]{1, 4, 16, 64}) {
                lab.cmd().set(key, "0"); tries.reset();
                var gave = new LongAdder(); var start = new CountDownLatch(1); var ready = new CountDownLatch(workers);
                try (var pool = Executors.newThreadPerTaskExecutor(Thread.ofPlatform().factory())) {
                    for (int w = 0; w < workers; w++) pool.submit(() -> {
                        var mine = lab.connect().sync();               // 지켜보기는 연결에 붙으니 저마다 하나씩
                        ready.countDown(); start.await();
                        for (int i = 0; i < 20; i++)
                            if (addOne(mine, key, 10, System.nanoTime() + 1_000_000_000L) == Outcome.GAVE_UP) gave.increment();
                        return null;
                    });
                    ready.await(); long t = System.nanoTime(); start.countDown();
                    pool.shutdown(); pool.awaitTermination(60, TimeUnit.SECONDS);
                    int value = Integer.parseInt(lab.cmd().get(key));
                    say("%5d명 %,8d %,10d %8d %8.0fms", workers, value, tries.sum(), gave.sum(), (System.nanoTime() - t) / 1e6);
                    check((long) workers * 20, value + gave.sum(), "고친 수와 포기한 수를 더하면 요청 수");
                }
            }
            lab.cmd().set(key, "0"); long t = System.nanoTime();
            together(64, () -> { for (int i = 0; i < 20; i++) lab.cmd().incr(key); return null; });
            say("같은 일을 INCR로: 64명, %s번, %.0fms", lab.cmd().get(key), (System.nanoTime() - t) / 1e6);
            check("1280", lab.cmd().get(key), "INCR는 하나도 잃지 않아요");
        }
    }
}
