package ch42;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.time.Duration;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 연습문제 42. 사용자는 1초 기다리고 떠나요. 서버는 언제까지 일하나요? */
public class BudgetQuiz {
    static final ExecutorService back = Executors.newVirtualThreadPerTaskExecutor();
    static String slowDb(long limitMs) throws Exception { return back.submit(() -> { pause(1200); return "DB의 값"; }).get(limitMs, TimeUnit.MILLISECONDS); }   // 이날은 DB도 1.2초

    // #region quiz
    static String before(RedisCommands<String, String> redis) throws Exception {
        for (int i = 0; i < 3; i++)
            try { return redis.get("lab05:x"); }           // 한 번에 0.3초까지
            catch (RedisException e) { /* 다시 */ }
        return slowDb(2_000);                              // 2초까지
    }
    // #endregion
    // #region deadline
    /** 끝나야 하는 시각을 들고 다녀요. 단계마다 남은 시간 안에서만 기다려요. */
    static String after(RedisCommands<String, String> redis, long deadline)
            throws Exception {
        try { return redis.get("lab05:x"); }               // 0.1초까지, 한 번만
        catch (RedisException e) { /* 원본으로 */ }
        long left = deadline - System.currentTimeMillis() - 100;   // 답을 만들 0.1초는 남겨요
        try { return slowDb(left); }
        catch (TimeoutException e) { return "지금은 보여 드리기 어려워요"; }
    }
    // #endregion
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            lab.cmd().set("lab05:x", "12"); lab.cmd().ping();
            for (int k = 0; k < 2; k++) {
                var client = RedisClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(lab.port).withTimeout(Duration.ofMillis(k == 0 ? 300 : 100)).build()); var redis = client.connect().sync(); redis.ping();
                sh("docker", "pause", lab.container); long t = System.currentTimeMillis();
                String v = k == 0 ? before(redis) : after(redis, t + 1000);
                double s = (System.currentTimeMillis() - t) / 1000.0; sh("docker", "unpause", lab.container);
                say("%s%n   서버가 답을 만든 때 %.1f초, 사용자는 %s%n   답: %s", (k == 0 ? "고치기 전" : "마감 시각을 들고 다니기"), s, s > 1 ? "1.0초에 떠났어요" : "기다리고 있어요", v);
                client.shutdown(0, 0, TimeUnit.SECONDS);
            }
        } finally { back.shutdownNow(); }
    }
}
