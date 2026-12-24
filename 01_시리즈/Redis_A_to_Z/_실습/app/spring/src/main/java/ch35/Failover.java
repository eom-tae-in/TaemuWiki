package ch35;

import lab.Sentinels;
import org.springframework.data.redis.connection.RedisSentinelConfiguration;
import org.springframework.data.redis.connection.lettuce.*;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.*;

import static lab.Lab.*;

/** 주 노드를 죽여요. 서버가 바뀐 때와 앱이 다시 되는 때는 얼마나 다른가요? */
public class Failover {
    static LettuceConnectionFactory follow(Sentinels s, Duration timeout) {
        // #region follow
        var where = new RedisSentinelConfiguration()
                .master(Sentinels.NAME)                         // 서버 주소가 아니라 이름
                .sentinel("127.0.0.1", s.sentinel[0])           // 물어볼 곳 셋
                .sentinel("127.0.0.1", s.sentinel[1])
                .sentinel("127.0.0.1", s.sentinel[2]);
        var client = LettuceClientConfiguration.builder()
                .commandTimeout(timeout).build();
        var factory = new LettuceConnectionFactory(where, client);
        // #endregion
        factory.afterPropertiesSet(); factory.start(); return factory;
    }
    static String after(long from, long at) { return String.format("%4.1f초", (at - from) / 1000.0); }

    public static void main(String[] args) throws Exception {
        try (var s = new Sentinels(2)) {
            var factory = follow(s, Duration.ofMillis(300)); var redis = new StringRedisTemplate(factory);
            redis.opsForValue().set("lab05:{A:B17}:view", "8:HELD");
            var ok = new ArrayList<Long>(); var acked = new TreeSet<Integer>(); int failed = 0, n = 0; long killed = 0, lastFail = 0;
            for (long end = System.currentTimeMillis() + 60_000; System.currentTimeMillis() < end; pause(20)) {
                n++;
                if (n == 40) { killed = System.currentTimeMillis(); s.signal(s.redis[0], "KILL"); }
                try { redis.opsForSet().add("lab05:{A}:acked", "" + n); ok.add(System.currentTimeMillis()); acked.add(n); }
                catch (Exception e) { failed++; lastFail = System.currentTimeMillis(); }
                if (killed > 0 && !ok.isEmpty() && ok.getLast() > lastFail && lastFail > 0 && System.currentTimeMillis() - lastFail > 1500) break;
            }
            final long k = killed, lf = lastFail; long first = ok.stream().filter(t -> t > lf).findFirst().orElseThrow();
            var seen = new LinkedHashMap<String, String>();
            seen.put("+sdown master", "Sentinel 하나가 안 보인다고 판단"); seen.put("+odown master", "정족수(2)가 같은 판단"); seen.put("+elected-leader", "전환을 맡을 하나를 뽑음");
            seen.put("+promoted-slave", "복제본이 주 노드가 됨"); seen.put("+switch-master", "Sentinel들이 새 주소를 말하기 시작");
            say("%s  주 노드를 죽임", after(k, k));
            var log = s.events(killed);
            seen.forEach((word, mean) -> log.stream().filter(e -> e.what().startsWith(word)).findFirst().ifPresent(e -> say("%s  %s (%s)", after(k, e.at()), mean, word.split(" ")[0])));
            say("%s  앱의 첫 성공. 그동안 실패 %d번", after(k, first), failed);
            var kept = redis.opsForSet().members("lab05:{A}:acked"); acked.removeIf(i -> kept.contains("" + i));
            say("옛 값 %s, 성공이라고 답했는데 없는 쓰기 %d건, 새 주 노드의 복제본 %s개", redis.opsForValue().get("lab05:{A:B17}:view"), acked.size(), s.cli(s.redis[1], "INFO", "replication").lines().filter(l -> l.startsWith("connected_slaves")).findFirst().orElse("").split(":")[1]);
            check(s.redis[1], s.primary(s.sentinel[1]), "새 주소");
            factory.destroy();
        }
    }
}
