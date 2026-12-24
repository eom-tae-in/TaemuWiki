import java.nio.ByteBuffer;
import java.nio.channels.Pipe;
import java.util.concurrent.*;

/** 200밀리초 뒤에 도착하는 답을 네 가지 방법으로 받아요. 부른 스레드가 그동안 무엇을 하는지 봐요. */
public class FourWays {
    static long start;
    static void log(String text) {
        System.out.printf("  %3d ms  [%s] %s%n", Math.round((System.nanoTime() - start) / 1e7) * 10,
                Thread.currentThread().getName(), text);
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }

    /** 200밀리초 뒤에 한 글자를 보내는 상대편 */
    static Pipe answerLater() throws Exception {
        Pipe pipe = Pipe.open();
        Thread.ofPlatform().daemon().name("상대편").start(() -> {
            sleep(200);
            try { pipe.sink().write(ByteBuffer.wrap(new byte[]{'R'})); } catch (Exception e) { throw new IllegalStateException(e); }
        });
        return pipe;
    }

    public static void main(String[] args) throws Exception {
        Thread.currentThread().setName("main");
        System.out.println("[부르고 멈추기] 동기 + 블로킹");
        Pipe p1 = answerLater(); start = System.nanoTime();
        // #region blocking
        log("읽기 시작");
        int n = p1.source().read(ByteBuffer.allocate(1));   // 여기서 멈춰요
        log("답 " + n + "글자 받음");
        // #endregion

        System.out.println("[자꾸 물어보기] 동기 + 논블로킹");
        Pipe p2 = answerLater(); start = System.nanoTime();
        // #region nonblocking
        p2.source().configureBlocking(false);
        int asked = 0, got;
        while ((got = p2.source().read(ByteBuffer.allocate(1))) == 0) {  // 0은 "아직"
            if (asked++ == 0) log("아직이래요. 다른 일을 하고 또 물어볼게요");
            sleep(50);                                                   // 다른 일
        }
        log("답 " + got + "글자 받음, '아직'을 들은 횟수 " + asked);
        // #endregion

        System.out.println("[맡기고 떠나기] 비동기");
        try (var pool = Executors.newSingleThreadExecutor(r -> new Thread(r, "일꾼"))) {
            start = System.nanoTime();
            // #region async
            var done = CompletableFuture.supplyAsync(
                    () -> { sleep(200); return "R"; }, pool)
                    .thenAccept(r -> log("답 " + r + "을 받아서 처리"));
            log("맡겼어요. 저는 다음 일을 해요");
            // #endregion
            done.get(5, TimeUnit.SECONDS);

            System.out.println("[맡기고 멈추기] 비동기로 맡긴 다음 바로 기다림");
            start = System.nanoTime();
            // #region asyncThenWait
            var future = CompletableFuture.supplyAsync(
                    () -> { sleep(200); return "R"; }, pool);
            log("맡겼어요");
            String r = future.get(5, TimeUnit.SECONDS);     // 여기서 멈춰요
            log("답 " + r + " 받음");
            // #endregion
        }
    }
}
