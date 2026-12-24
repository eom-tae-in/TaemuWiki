package ch40;

import lab.*;

import java.util.*;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 서버가 1초 멈춰요. 재는 방법 둘로 같은 10초를 재면 숫자가 같을까요? */
public class WhoWaited {
    static final int EVERY_MS = 1, SECONDS = 10;

    // #region loops
    /** 답을 받은 다음에 다음 것을 보내요. 멈춰 있는 동안에는 재는 쪽도 멈춰요. */
    static long[] oneByOne(Raw redis, long end) throws Exception {
        var took = new ArrayList<Long>();
        while (System.nanoTime() < end) {
            long t = System.nanoTime();
            redis.ask("GET", "lab05:x");
            took.add(System.nanoTime() - t);
            pause(EVERY_MS);
        }
        return took.stream().mapToLong(x -> x).toArray();
    }
    // #endregion
    /** 사람은 서버가 멈춰도 계속 와요. 오기로 한 시각부터 재요. */
    static long[] keepComing(Lab lab, long start, int people) throws Exception {
        var link = lab.connect(); long[] took = new long[people]; var done = new CountDownLatch(people);
        for (int i = 0; i < people; i++) {
            int me = i;
            // #region due
            long due = start + i * EVERY_MS * 1_000_000L;     // 이 사람이 오기로 한 시각
            waitUntil(due);
            link.async().get("lab05:x").whenComplete((v, e) -> {
                took[me] = System.nanoTime() - due;           // 보낸 때가 아니라 온 때부터
                done.countDown();
            });
            // #endregion
        }
        done.await(); link.close(); return took;
    }
    static void waitUntil(long due) throws InterruptedException {
        for (long left; (left = due - System.nanoTime()) > 0; ) if (left > 200_000) Thread.sleep(0, 100_000); else Thread.onSpinWait();
    }
    static void tell(String title, long[] ns) {
        say("%s 잰 것 %,6d개   p99 %6.2fms   0.1초 넘게 기다린 요청 %,3d개", pad(title, 24), ns.length,
                Times.at(99, ns), Arrays.stream(ns).filter(x -> x > 100_000_000).count());
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var one = new Raw(lab.port)) {
            lab.cmd().set("lab05:x", "12"); for (int i = 0; i < 3000; i++) one.ask("GET", "lab05:x");
            keepComing(lab, System.nanoTime(), 2000);
            long start = System.nanoTime();
            var a = CompletableFuture.supplyAsync(() -> { try { return oneByOne(one, start + SECONDS * 1_000_000_000L); } catch (Exception e) { throw new CompletionException(e); } });
            var b = CompletableFuture.supplyAsync(() -> { try { return keepComing(lab, start, SECONDS * 1000 / EVERY_MS); } catch (Exception e) { throw new CompletionException(e); } });
            pause(4000); lab.cli("CLIENT", "PAUSE", "1000", "ALL");
            tell("답을 받고 다음을 보내기", a.get());
            tell("정한 시각마다 보내기", b.get());
        }
    }
}
