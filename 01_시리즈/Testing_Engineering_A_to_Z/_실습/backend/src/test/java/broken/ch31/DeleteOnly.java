package broken.ch31;

import bike.cache.BikeCache;
import io.lettuce.core.api.sync.RedisCommands;

import java.util.Map;

/** 결함: 지우기만 하고, 넣을 때 비교하지 않아요. */
public class DeleteOnly extends BikeCache {
    private final RedisCommands<String, String> redis;
    public DeleteOnly(RedisCommands<String, String> redis, String prefix) { super(redis, prefix); this.redis = redis; }
    // #region wrong
    @Override public void invalidate(String bike, int version) { redis.del(key(bike)); }
    @Override public boolean put(String bike, Seen seen) {
        redis.hset(key(bike), Map.of("version", "" + seen.version(), "state", seen.state()));
        return redis.pexpire(key(bike), 30_000);
    }
    // #endregion
}
