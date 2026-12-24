package ch42;

import io.lettuce.core.*;
import lab.*;

import java.time.Duration;
import java.util.concurrent.*;
import java.util.function.Supplier;

import static lab.Lab.*;

/** 화면 서버, 대여소 서비스, Redis 도우미가 저마다 세 번씩 해 봐요. Redis에는 몇 번 닿을까요? */
public class Retries {
    // #region three
    static <T> T three(Supplier<T> work) {              // 실패하면 세 번까지
        for (int i = 1; ; i++)
            try { return work.get(); }
            catch (RedisException e) { if (i == 3) throw e; }
    }
    // #endregion
    // #region budget
    /** 다시 보내기의 예산. 요청 열 번에 한 번꼴로만 다시 보낼 수 있어요. */
    static final class Budget {
        private double left = 10;                        // 처음에 조금 줘요
        synchronized void earn() { left = Math.min(10, left + 0.1); }
        synchronized boolean spend() { if (left < 1) return false; left--; return true; }
    }
    static <T> T once(Budget budget, Supplier<T> work) {
        budget.earn();
        try { return work.get(); }
        catch (RedisException e) { if (budget.spend()) return work.get(); throw e; }
    }
    // #endregion
    static int arrived(Lab lab) {
        var m = java.util.regex.Pattern.compile("cmdstat_get:calls=(\\d+)").matcher(lab.cli("INFO", "commandstats")); return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var road = new Relay(lab.port, 0)) {
            lab.cmd().set("lab05:x", "12");
            var client = RedisClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(road.port()).withTimeout(Duration.ofMillis(50)).build()); var redis = client.connect().sync(); redis.ping();
            road.swallowReplies(true);                    // 요청은 가는데 답이 오지 않아요
            Supplier<String> ask = () -> redis.get("lab05:x"); var budget = new Budget();
            String[] names = {"다시 보내지 않기", "한 층에서 세 번", "세 층에서 세 번씩", "한 층에서, 예산 안에서"};
            for (int k = 0; k < 4; k++) {
                int kind = k; lab.cli("CONFIG", "RESETSTAT");
                together(100, () -> switch (kind) { case 0 -> ask.get(); case 1 -> three(ask); case 2 -> three(() -> three(() -> three(ask))); default -> once(budget, ask); });
                pause(100); say("%s  사용자 요청 100번   Redis에 닿은 명령 %,5d번", pad(names[k], 24), arrived(lab));
            }
            client.shutdown(0, 0, TimeUnit.SECONDS);
        }
    }
}
