package ch11;

import io.lettuce.core.ScriptOutputType;
import lab.Lab;

import static lab.Lab.*;

/** 인기 대여소 100곳을 자주 읽는 동안, 한 번만 읽는 키가 밀려들면 인기 있는 것이 살아남는지 봐요. */
public class WhoSurvives {
    public static void main(String[] args) throws Exception {
        for (String policy : new String[]{"allkeys-random", "allkeys-lru", "allkeys-lfu"}) {
            try (var lab = Lab.redis("--maxmemory", "12mb", "--maxmemory-policy", policy)) {
                var redis = lab.cmd();
                redis.eval("for i=1,100 do redis.call('SET','lab05:{hot'..i..'}:v',string.rep('h',500)) end", ScriptOutputType.STATUS);
                // #region mix
                // 인기 100곳을 스무 번씩 읽고 20ms 쉬기를 되풀이한 다음
                for (int r = 0; r < 20; r++) {
                    redis.eval("for k=1,20 do for i=1,100 do redis.call('GET','lab05:{hot'..i..'}:v') end end", ScriptOutputType.STATUS);
                    pause(20);
                }
                pause(1100);
                // 한 번만 쓰고 다시 안 볼 키 5만 개가 밀려들어요
                var many = lab.connect().async();
                var last = many.set("lab05:{scan0}:v", "s");
                for (int i = 1; i <= 50_000; i++) last = many.set("lab05:{scan" + i + "}:v", "s".repeat(500));
                last.get(30, java.util.concurrent.TimeUnit.SECONDS);
                // #endregion
                Object left = redis.eval("local n=0 for i=1,100 do n=n+redis.call('EXISTS','lab05:{hot'..i..'}:v') end return n", ScriptOutputType.INTEGER);
                say("%-15s 인기 100곳 가운데 살아남은 것 %s곳 (전체 키 %,d개)", policy, left, redis.dbsize());
            }
        }
    }
}
