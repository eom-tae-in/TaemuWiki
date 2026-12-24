package bike.cache;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;

import java.time.Duration;
import java.util.Optional;

/** 화면에 보여 줄 자전거 상태를 Redis에 담아요. 승인할지는 여기서 정하지 않아요. */
public class BikeCache {
    public record Seen(String state, int version) {}
    static final Duration TTL = Duration.ofSeconds(30);

    private final RedisCommands<String, String> redis;
    private final String prefix;                    // 테스트마다 달라요
    public BikeCache(RedisCommands<String, String> redis, String prefix) { this.redis = redis; this.prefix = prefix; }

    // #region put
    /** 더 새 버전을 기억하고 있으면 넣지 않아요. 비교와 저장을 Redis가 한 번에 해요. */
    private static final String PUT = """
            local known = tonumber(redis.call('HGET', KEYS[1], 'version') or '-1')
            if known > tonumber(ARGV[1]) then return 0 end
            redis.call('HSET', KEYS[1], 'version', ARGV[1], 'state', ARGV[2])
            redis.call('PEXPIRE', KEYS[1], ARGV[3])
            return 1""";

    public boolean put(String bike, Seen seen) {
        Long done = redis.eval(PUT, ScriptOutputType.INTEGER,
                new String[]{prefix + bike},
                "" + seen.version(), seen.state(), "" + TTL.toMillis());
        return done == 1;
    }
    /** 지우는 대신 새 버전만 적어 둬요. 값은 비어 있어요. */
    public void invalidate(String bike, int version) {
        put(bike, new Seen("", version));
    }
    // #endregion

    public Optional<Seen> get(String bike) {
        var h = redis.hgetall(prefix + bike);
        if (h.isEmpty() || h.get("state").isEmpty()) return Optional.empty();
        return Optional.of(new Seen(h.get("state"), Integer.parseInt(h.get("version"))));
    }
    public long ttlMillis(String bike) { return redis.pttl(prefix + bike); }
    public String key(String bike) { return prefix + bike; }
}
