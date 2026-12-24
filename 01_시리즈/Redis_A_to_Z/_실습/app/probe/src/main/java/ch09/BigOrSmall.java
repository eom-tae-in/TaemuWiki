package ch09;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.regex.Pattern;

import static lab.Lab.*;

/** 10만 곳의 남은 대수를 키 하나, 작은 키 10만 개, 100개씩 묶은 Hash로 담고 견줘요. */
public class BigOrSmall {
    static final int N = 100_000;

    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            say("%-26s %8s %12s %12s %12s", "", "메모리", "한 곳 읽기", "지우기 DEL", "전부 꺼내기");
            shape(redis, "큰 Hash 하나", "redis.call('HSET','lab05:{A}:left','S'..i,i%16)",
                    c -> c.hget("lab05:{A}:left", "S777"), "hget",
                    c -> c.hgetall("lab05:{A}:left"), "hgetall",
                    c -> c.del("lab05:{A}:left"));
            // #region bucket
            shape(redis, "100개씩 묶은 Hash 1천 개",
                    "redis.call('HSET','lab05:{A:'..math.floor(i/100)..'}:left','S'..i,i%16)",
                    c -> c.hget("lab05:{A:" + 777 / 100 + "}:left", "S777"), "hget",
                    c -> c.hgetall("lab05:{A:7}:left"), "hgetall",
                    c -> c.del("lab05:{A:7}:left"));
            // #endregion
            shape(redis, "작은 키 10만 개", "redis.call('SET','lab05:{A:S'..i..'}:left',i%16)",
                    c -> c.get("lab05:{A:S777}:left"), "get", null, null,
                    c -> c.del("lab05:{A:S777}:left"));
            shape(redis, "작은 키, 긴 이름",
                    "redis.call('SET','seoul-public-bike:production:station:{region-A:S'..i..'}:available-bikes',i%16)",
                    c -> c.get("seoul-public-bike:production:station:{region-A:S777}:available-bikes"), "get", null, null,
                    c -> c.del("seoul-public-bike:production:station:{region-A:S777}:available-bikes"));
        }
    }

    interface Work { Object run(RedisCommands<String, String> c); }

    static void shape(RedisCommands<String, String> redis, String name, String body, Work read, String readCmd,
                      Work all, String allCmd, Work del) {
        redis.flushall();
        long before = used(redis);
        redis.eval("for i=1," + N + " do " + body + " end", ScriptOutputType.STATUS);
        double mb = (used(redis) - before) / 1048576.0;
        String one = usec(redis, readCmd, read);
        String whole = all == null ? "-" : usec(redis, allCmd, all);
        String gone = usec(redis, "del", del);
        say("%-26s %6.1fMB %12s %12s %12s", name, mb, one, gone, whole);
    }

    static String usec(RedisCommands<String, String> redis, String command, Work work) {
        redis.configResetstat();
        work.run(redis);
        var m = Pattern.compile("cmdstat_" + command + ":.*usec_per_call=([\\d.]+)").matcher(redis.info("commandstats"));
        check(m.find(), command + " 통계가 있어요");
        return "%,.0fµs".formatted(Double.parseDouble(m.group(1)));
    }

    static long used(RedisCommands<String, String> redis) {
        var m = Pattern.compile("used_memory:(\\d+)").matcher(redis.info("memory"));
        check(m.find(), "used_memory가 있어요");
        return Long.parseLong(m.group(1));
    }
}
