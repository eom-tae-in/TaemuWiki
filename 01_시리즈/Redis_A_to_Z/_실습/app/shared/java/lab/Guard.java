package lab;

import io.lettuce.core.KeyValue;
import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** guard.lua를 자바에서 부르는 얇은 껍데기예요. */
public class Guard {
    static final String SCRIPT = script("guard.lua");
    final RedisCommands<String, String> redis;
    public Guard(RedisCommands<String, String> redis) { this.redis = redis; }

    // #region guard
    /** 처음 채우거나 복구할 때만 불러요. 조회하는 길에서는 부르지 않아요. */
    public String seed(String tenant, String bike, int version) {
        return call(tenant, bike, "seed", version);
    }
    /** 원본의 변경이 확정된 뒤에 불러요. */
    public String advance(String tenant, String bike, int version) {
        return call(tenant, bike, "advance", version);
    }
    /** 조회가 원본에서 읽은 것을 저장해요. */
    public String fill(String tenant, String bike, Bikes.Snap s) {
        return call(tenant, bike, "fill", s.version(), s.state());
    }

    /** 두 키를 한 번에 읽고, 버전이 맞을 때만 적중으로 쳐요. 아니면 null이에요. */
    public String read(String tenant, String bike) {
        var two = redis.mget(rev(tenant, bike), snap(tenant, bike));
        if (!two.stream().allMatch(KeyValue::hasValue)) return null;
        String version = two.get(0).getValue(), body = two.get(1).getValue();
        return body.startsWith(version + ":") ? body : null;
    }
    // #endregion

    static String rev(String tenant, String bike)  { return "lab05:{" + tenant + ":" + bike + "}:rev"; }
    static String snap(String tenant, String bike) { return "lab05:{" + tenant + ":" + bike + "}:snap"; }

    private String call(String tenant, String bike, String op, int version, String... more) {
        String[] args = new String[2 + more.length];
        args[0] = op; args[1] = "" + version;
        System.arraycopy(more, 0, args, 2, more.length);
        String[] keys = {rev(tenant, bike), snap(tenant, bike)};
        try { return redis.evalsha(redis.digest(SCRIPT), ScriptOutputType.VALUE, keys, args); }
        catch (io.lettuce.core.RedisNoScriptException forgotten) { return redis.eval(SCRIPT, ScriptOutputType.VALUE, keys, args); }
    }

    public static String script(String name) {
        try { return Files.readString(Path.of("standalone/scripts", name)); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
