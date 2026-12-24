package ch07;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import static lab.Lab.*;

/** 같은 방문자를 Set, Bitmap, HyperLogLog, Bloom 필터에 넣고 메모리와 정확도를 견줘요. */
public class CountVisitors {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            say("메모리 (번호가 1부터 빽빽할 때)");
            say("%-14s %12s %12s %12s %16s", "방문자", "Set", "Bitmap", "HyperLogLog", "HLL이 센 수(오차)");
            for (int n : new int[]{100, 1_000, 10_000, 100_000, 1_000_000}) {
                fill(redis, n, 1);
                long guess = redis.pfcount("lab05:{A}:hll");
                say("%,10d명 %12s %12s %12s %,14d (%+.2f%%)", n, size(redis, "set"), size(redis, "bits"), size(redis, "hll"),
                        guess, 100.0 * (guess - n) / n);
                check((long) n, redis.bitcount("lab05:{A}:bits"), "비트는 정확해요");
                check((long) n, redis.scard("lab05:{A}:set"), "집합은 정확해요");
            }
            say("");
            say("번호가 800씩 띄엄띄엄이면 (방문자 100,000명, 가장 큰 번호 8천만)");
            fill(redis, 100_000, 800);
            say("  Set %s, Bitmap %s, HyperLogLog %s", size(redis, "set"), size(redis, "bits"), size(redis, "hll"));

            say("");
            say("Bloom 필터: 100,000명을 넣고, 온 적 없는 100,000명을 물어봐요");
            for (String rate : new String[]{"0.01", "0.001"}) {
                redis.del("lab05:{A}:bloom");
                // #region bloom
                Object wrong = redis.eval("""
                        redis.call('BF.RESERVE', KEYS[1], ARGV[1], 100000)
                        for i = 1, 100000 do redis.call('BF.ADD', KEYS[1], 'U' .. i) end
                        local missed, wrong = 0, 0
                        for i = 1, 100000 do
                          if redis.call('BF.EXISTS', KEYS[1], 'U' .. i) == 0 then missed = missed + 1 end
                          if redis.call('BF.EXISTS', KEYS[1], 'X' .. i) == 1 then wrong = wrong + 1 end
                        end
                        return missed .. ' ' .. wrong""", ScriptOutputType.VALUE,
                        new String[]{"lab05:{A}:bloom"}, rate);
                // #endregion
                String[] r = wrong.toString().split(" ");
                say("  목표 오류율 %s: 메모리 %s, 온 사람을 못 알아봄 %s번, 안 온 사람을 왔다고 함 %s번", rate, size(redis, "bloom"), r[0], r[1]);
                check("0", r[0], "있는 것을 없다고 하지는 않아요");
            }
        }
    }

    static void fill(RedisCommands<String, String> redis, int n, int step) {
        redis.del("lab05:{A}:set", "lab05:{A}:bits", "lab05:{A}:hll");
        // #region fill
        redis.eval("""
                for i = 1, tonumber(ARGV[1]) do
                  local id = i * tonumber(ARGV[2])
                  redis.call('SADD', KEYS[1], id)          -- 번호를 그대로 모아요
                  redis.call('SETBIT', KEYS[2], id, 1)     -- 번호 자리의 비트를 켜요
                  redis.call('PFADD', KEYS[3], id)         -- 흔적만 남겨요
                end""", ScriptOutputType.STATUS,
                new String[]{"lab05:{A}:set", "lab05:{A}:bits", "lab05:{A}:hll"}, "" + n, "" + step);
        // #endregion
    }

    static String size(RedisCommands<String, String> redis, String kind) {
        double b = redis.memoryUsage("lab05:{A}:" + kind);
        return b < 1024 ? "%.0fB".formatted(b) : b < 1 << 20 ? "%.1fKB".formatted(b / 1024) : "%.1fMB".formatted(b / (1 << 20));
    }
}
