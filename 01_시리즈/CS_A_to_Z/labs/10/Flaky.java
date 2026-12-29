import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 같은 코드를 "조금 기다리기"와 "끝났다는 신호 기다리기"로 시험해요. */
public class Flaky {
    public static void main(String[] args) throws Exception {
        int rounds = 300, sleepOk = 0, signalOk = 0;
        var pool = Executors.newFixedThreadPool(2);
        for (int i = 0; i < 6; i++) Thread.ofPlatform().daemon().start(() -> { while (true) Thread.onSpinWait(); });   // 바쁜 CI 서버 흉내
        for (int i = 0; i < rounds; i++) {
            var sent = new AtomicBoolean();
            pool.submit(() -> { work(); sent.set(true); });
            Thread.sleep(5);                                   // 이쯤이면 끝났겠지
            if (sent.get()) sleepOk++;

            var done = new CountDownLatch(1);
            pool.submit(() -> { work(); done.countDown(); });
            if (done.await(5, TimeUnit.SECONDS)) signalOk++;    // 끝나면 바로, 안 끝나면 5초까지
        }
        pool.shutdown();
        System.out.println("5ms 기다리고 확인: " + sleepOk + "/" + rounds + " 통과,  신호를 기다림: " + signalOk + "/" + rounds + " 통과");
        System.exit(0);
    }
    static void work() { long end = System.nanoTime() + 2_000_000; while (System.nanoTime() < end); }                     // 2ms쯤 걸리는 알림
}
