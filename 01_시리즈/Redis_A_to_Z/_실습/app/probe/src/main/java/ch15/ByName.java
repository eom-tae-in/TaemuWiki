package ch15;

import io.lettuce.core.RedisNoScriptException;
import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.nio.file.Files;
import java.nio.file.Path;

import static lab.Lab.*;

/** 스크립트를 이름표(SHA1)로 부르고, 서버가 잊었으면 글 전체를 다시 보내요. */
public class ByName {
    // #region run
    static String run(RedisCommands<String, String> redis,
                      String script, String[] keys, String... args) {
        String sha = redis.digest(script);                 // 앱에서 계산해요
        try { return redis.evalsha(sha, ScriptOutputType.VALUE, keys, args); }
        catch (RedisNoScriptException forgotten) {         // 다시 켰거나 다른 서버예요
            say("   서버가 모르는 이름표예요. 글 전체를 다시 보내요");
            return redis.eval(script, ScriptOutputType.VALUE, keys, args);
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String guard = Files.readString(Path.of("standalone/scripts/guard.lua"));
        String[] keys = {"lab05:{A:B17}:rev", "lab05:{A:B17}:snap"};
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            say("guard.lua는 %,d바이트, 이름표는 %d바이트", guard.length(), redis.digest(guard).length());
            say("처음: %s", run(redis, guard, keys, "seed", "7"));
            say("다음: %s", run(redis, guard, keys, "fill", "7", "AVAILABLE"));
            redis.scriptFlush();
            say("스크립트 기억을 비운 뒤: %s", run(redis, guard, keys, "advance", "8"));
            say("그다음: %s", run(redis, guard, keys, "fill", "7", "AVAILABLE"));
            check("[8, null]", redis.mget(keys).stream().map(v -> v.getValueOrElse(null)).toList().toString(), "7은 못 들어왔어요");
        }
    }
}
