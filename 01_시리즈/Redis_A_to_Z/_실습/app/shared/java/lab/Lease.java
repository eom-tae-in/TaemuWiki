package lab;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.sync.RedisCommands;

/** 유효기간이 있는 권한. 잡을 때마다 새 이름을 써요. */
public class Lease {
    static final String FREE = Guard.script("release.lua"), RENEW = Guard.script("renew.lua");
    final RedisCommands<String, String> redis;
    final String key;
    public Lease(RedisCommands<String, String> redis, String key) { this.redis = redis; this.key = key; }

    // #region lease
    /** 비어 있을 때만 잡아요. owner는 잡을 때마다 새로 만든 값이에요. */
    public boolean take(String owner, long ms) {
        return "OK".equals(redis.set(key, owner, SetArgs.Builder.nx().px(ms)));
    }
    /** 아직 내 것일 때만 기한을 미뤄요. */
    public boolean renew(String owner, long ms) { return mineThen(RENEW, owner, "" + ms); }
    /** 아직 내 것일 때만 놓아요. */
    public boolean free(String owner) { return mineThen(FREE, owner); }

    private boolean mineThen(String script, String... args) {
        Long done = redis.eval(script, ScriptOutputType.INTEGER, new String[]{key}, args);
        return done == 1;
    }
    // #endregion
}
