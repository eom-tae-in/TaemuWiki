package ch35;

import io.lettuce.core.ReadFrom;
import lab.Sentinels;
import org.springframework.data.redis.connection.RedisSentinelConfiguration;
import org.springframework.data.redis.connection.lettuce.*;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

import static lab.Lab.*;

/** 주 노드가 죽지 않고 얼었어요. 연결은 끊기지 않았고 답만 안 와요. 앱은 새 주 노드로 옮겨 가나요? */
public class StuckLink {
    static final String KEY = "lab05:{A:B17}:view";

    static LettuceConnectionFactory open(Sentinels s, boolean listen) {
        var where = new RedisSentinelConfiguration().master(Sentinels.NAME);
        for (int p : s.sentinel) where.sentinel("127.0.0.1", p);
        // #region listen
        var client = LettuceClientConfiguration.builder()
                .commandTimeout(Duration.ofMillis(300));
        if (listen) client.readFrom(ReadFrom.UPSTREAM); // Sentinel의 알림을 들어요
        var factory = new LettuceConnectionFactory(where, client.build());
        // #endregion
        factory.afterPropertiesSet(); factory.start(); return factory;
    }
    /** 다시 될 때까지의 초. 한도 안에 안 되면 -1이에요. */
    static double again(StringRedisTemplate redis, long from, int limit) {
        while (System.currentTimeMillis() - from < limit) {
            try { redis.opsForValue().set(KEY, "10:HELD"); return (System.currentTimeMillis() - from) / 1000.0; }
            catch (Exception e) { pause(50); }
        }
        return -1;
    }
    public static void main(String[] args) {
        for (int how = 0; how < 3; how++)
            try (var s = new Sentinels(2)) {
                var factory = open(s, how == 1); var redis = new StringRedisTemplate(factory);
                redis.opsForValue().set(KEY, "8:HELD"); pause(300);
                long t = System.currentTimeMillis(); s.signal(s.redis[0], "STOP");
                double ok = again(redis, t, how == 2 ? 6_000 : 15_000);
                String after = "";
                if (how == 2) { factory.resetConnection(); ok = again(redis, t, 15_000); after = " (6초에 연결을 버리고 새로 이음)"; }
                say("%s %s%s", new String[]{"그냥 Sentinel 설정:      ", "readFrom(UPSTREAM)까지:  ", "막힌 연결을 버리면:      "}[how],
                        ok < 0 ? "15초가 지나도 실패" : String.format("%.1f초 뒤 성공", ok), after);
                check(s.redis[1], s.primary(s.sentinel[0]), "Sentinel은 이미 옮겼어요");
                s.signal(s.redis[0], "CONT"); factory.destroy();
            }
    }
}
