package ch05;

import io.lettuce.core.LPosArgs;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.regex.Pattern;

import static lab.Lab.*;

/** 든 것이 열 배씩 늘 때 명령의 실행 시간이 어떻게 느는지, 서버가 잰 값(INFO commandstats)으로 견줘요. */
public class GrowingN {
    interface Work { Object run(RedisCommands<String, String> c, String key, int i, int n); }

    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            int[] sizes = {1_000, 10_000, 100_000, 1_000_000};
            for (int n : sizes) {
                redis.eval("""
                        for i=1,tonumber(ARGV[1]) do
                          redis.call('RPUSH',KEYS[1],'m'..i)
                          redis.call('SADD',KEYS[2],'m'..i)
                          redis.call('ZADD',KEYS[3],i,'m'..i)
                        end""", io.lettuce.core.ScriptOutputType.STATUS,
                        new String[]{"lab05:{A}:list" + n, "lab05:{A}:set" + n, "lab05:{A}:zset" + n}, "" + n);
            }
            say("%-34s %10s %10s %10s %10s", "든 것의 수", "1천", "1만", "10만", "100만");
            row(lab, sizes, "LPOS 끝에 있는 것 찾기", "lpos", "list", (c, k, i, n) -> c.lpos(k, "m" + (n - i % 10)));
            row(lab, sizes, "SISMEMBER 있는지 묻기", "sismember", "set", (c, k, i, n) -> c.sismember(k, "m" + (n - i % 10)));
            row(lab, sizes, "ZRANK 몇 등인지", "zrank", "zset", (c, k, i, n) -> c.zrank(k, "m" + (n / 2 + i)));
            row(lab, sizes, "ZRANGE 앞의 10명", "zrange", "zset", (c, k, i, n) -> c.zrange(k, 0, 9));
            row(lab, sizes, "LRANGE 앞의 10개", "lrange", "list", (c, k, i, n) -> c.lrange(k, 0, 9));
            row(lab, sizes, "LINDEX 한가운데", "lindex", "list", (c, k, i, n) -> c.lindex(k, n / 2));
        }
    }

    static void row(Lab lab, int[] sizes, String name, String command, String kind, Work work) {
        var c = lab.cmd();
        var line = new StringBuilder("%-32s".formatted(name));
        for (int n : sizes) {
            c.configResetstat();
            for (int i = 0; i < 200; i++) work.run(c, "lab05:{A}:" + kind + n, i, n);
            var m = Pattern.compile("cmdstat_" + command + ":.*usec_per_call=([\\d.]+)").matcher(c.info("commandstats"));
            check(m.find(), "명령 통계가 있어요");
            line.append("%9.1fµs".formatted(Double.parseDouble(m.group(1))));
        }
        say("%s", line);
    }
}
