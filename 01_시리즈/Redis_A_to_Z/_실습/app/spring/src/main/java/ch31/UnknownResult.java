package ch31;

import io.lettuce.core.*;
import lab.*;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static lab.Lab.*;

/** 답이 안 오면 실행되지 않은 건가요? 다시 이어지면 Lettuce가 무엇을 하나요? */
public class UnknownResult {
    static RedisClient client(Relay road, ClientOptions options) { var c = RedisClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(road.port()).withTimeout(Duration.ofMillis(300)).build()); c.setOptions(options); return c; }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var road = new Relay(lab.port, 0)) {
            var c = client(road, ClientOptions.create()); var redis = c.connect().sync(); redis.ping();
            road.swallowReplies(true);                                              // 요청은 가고 답만 사라져요
            say("답이 사라진 INCR: %s, Redis의 값 %s", told(() -> redis.incr("a")), lab.cmd().get("a"));
            say("앱이 한 번 더:     %s, Redis의 값 %s", told(() -> redis.incr("a")), lab.cmd().get("a"));
            road.swallowReplies(false); road.cut(); c.shutdown(0, 1, TimeUnit.SECONDS);

            // #region options
            var careful = ClientOptions.builder()
                    .replayFilter(cmd -> cmd.getType().toString().equals("INCR"))   // 다시 보내지 않아요
                    .disconnectedBehavior(
                            ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)     // 끊겨 있으면 바로 오류
                    .build();
            // #endregion
            for (var o : new Object[][]{{"기본값", ClientOptions.create(), "b"}, {"INCR은 다시 안 보내기", careful, "c"}}) {
                var k = client(road, (ClientOptions) o[1]); var conn = k.connect(); conn.setTimeout(Duration.ofSeconds(5)); conn.sync().ping(); String key = (String) o[2];
                road.swallowReplies(true);
                var answer = conn.async().incr(key); pause(100);                    // Redis는 이미 1로 만들었어요
                road.swallowReplies(false); road.cut();                             // 답이 오기 전에 연결이 끊겨요
                String got = told(() -> answer.get(1, TimeUnit.SECONDS));
                say("%s: 한 번 부른 INCR의 답 %s, Redis의 값 %s", o[0], got, lab.cmd().get(key));
                k.shutdown(0, 1, TimeUnit.SECONDS);
            }

            for (var o : new Object[][]{{"기본값", ClientOptions.create()}, {"바로 거절", careful}}) {
                var k = client(road, (ClientOptions) o[1]); var conn = k.connect(); conn.sync().ping();
                road.refuse(true); road.cut(); pause(150);
                long t = System.nanoTime(); String r = told(() -> conn.sync().get("a")); long ms = (System.nanoTime() - t) / 1_000_000;
                say("끊겨 있는 동안의 GET, %s: %s, %s", o[0], r, ms < 100 ? "바로" : "0.3초를 기다림");
                road.refuse(false); k.shutdown(0, 1, TimeUnit.SECONDS);
            }
        }
    }
}
