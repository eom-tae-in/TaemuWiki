package moduta;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;

/** Redis 한 대에 두는 락이에요. 값에는 "누가 잡았나"를 적어요. */
class RedisLock implements AutoCloseable {
    final RedisClient client = RedisClient.create("redis://" + System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost") + ":36379");
    final RedisCommands<String, String> redis = client.connect().sync();

    // #region take
    /** 비어 있을 때만 잡아요. 못 놓아도 ms가 지나면 사라져요. */
    boolean take(String name, String owner, long ms) {
        return redis.set(name, owner, SetArgs.Builder.nx().px(ms)) != null;
    }
    // #endregion

    // #region free
    static final String FREE_IF_MINE = """
            if redis.call('GET', KEYS[1]) == ARGV[1]
            then return redis.call('DEL', KEYS[1]) else return 0 end
            """;

    /** 확인과 삭제를 Redis 안에서 한 번에 해요. */
    boolean free(String name, String owner) {
        Long gone = redis.eval(FREE_IF_MINE, ScriptOutputType.INTEGER,
                new String[]{name}, owner);
        return gone == 1;
    }
    // #endregion

    // #region renew
    static final String RENEW_IF_MINE = """
            if redis.call('GET', KEYS[1]) == ARGV[1]
            then return redis.call('PEXPIRE', KEYS[1], ARGV[2])
            else return 0 end
            """;

    /** 아직 내 것일 때만 기한을 미뤄요. false면 이미 잃은 거예요. */
    boolean renew(String name, String owner, long ms) {
        Long ok = redis.eval(RENEW_IF_MINE, ScriptOutputType.INTEGER,
                new String[]{name}, owner, Long.toString(ms));
        return ok == 1;
    }
    // #endregion
    String owner(String name) { String s = redis.get(name); return s == null ? "없음" : s; }
    @Override public void close() { client.shutdown(); }
}
