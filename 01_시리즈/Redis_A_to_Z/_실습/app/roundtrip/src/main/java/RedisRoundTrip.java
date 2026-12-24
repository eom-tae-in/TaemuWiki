import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

public class RedisRoundTrip {
    public static void main(String[] args) {
        int port = Integer.parseInt(args[0]);
        var config = new RedisStandaloneConfiguration("127.0.0.1", port);
        var factory = new LettuceConnectionFactory(config);
        factory.afterPropertiesSet();
        try {
            var redis = new StringRedisTemplate(factory);
            String a = "lab05:{A:B17}:spring";
            String b = "lab05:{B:B17}:spring";
            var values = redis.opsForValue();
            values.set(a, "8:HELD", Duration.ofSeconds(30));
            values.set(b, "7:AVAILABLE", Duration.ofSeconds(30));
            var read = values.multiGet(List.of(a, b));
            if (!List.of("8:HELD", "7:AVAILABLE").equals(read)) {
                throw new AssertionError("bad values " + read);
            }
            long ttl = redis.getExpire(a, TimeUnit.MILLISECONDS);
            if (ttl <= 0 || ttl > 30000) throw new AssertionError("ttl=" + ttl);
            var compare = new DefaultRedisScript<Long>(
                "if redis.call('GET', KEYS[1]) == ARGV[1] then " +
                "return redis.call('DEL', KEYS[1]) end return 0", Long.class);
            Long stale = redis.execute(compare, List.of(a), "7:AVAILABLE");
            Long same = redis.execute(compare, List.of(a), "8:HELD");
            if (!Long.valueOf(0).equals(stale) || !Long.valueOf(1).equals(same)
                    || values.get(a) != null || !"7:AVAILABLE".equals(values.get(b))) {
                throw new AssertionError("compare/delete or tenant scope");
            }
            System.out.println("read=" + read + " ttl=positive delete=" + stale + "," + same);
        } finally {
            factory.destroy();
        }
    }
}
