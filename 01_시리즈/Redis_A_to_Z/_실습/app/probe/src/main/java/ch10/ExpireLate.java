package ch10;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.regex.Pattern;

import static lab.Lab.*;

/** 같은 순간 끝나는 키 30만 개. 읽으면 바로 없지만, 메모리에서는 조금씩 사라져요. */
public class ExpireLate {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            long when = System.currentTimeMillis() + 4_000;
            redis.eval("""
                    for i=1,300000 do redis.call('SET','lab05:{x'..i..'}:v',string.rep('x',100),'PXAT',ARGV[1]) end
                    for i=1,300000 do redis.call('SET','lab05:{y'..i..'}:v','1','EX',3600) end""",
                    ScriptOutputType.STATUS, new String[0], "" + when);
            double full = mb(redis);
            say("넣은 뒤: 키 %,d개, 메모리 %.0fMB. 30만 개는 같은 순간에 끝나요", redis.dbsize(), full);
            pause(Math.max(0, when - System.currentTimeMillis()));
            String first = redis.get("lab05:{x150000}:v");
            check(null, first, "기한이 지나면 읽히지 않아요");
            long t0 = System.currentTimeMillis();
            say("%8s %12s %10s %10s", "지난 시간", "세어진 키", "메모리", "GET");
            for (int ms : new int[]{0, 100, 200, 500, 1000, 2000, 4000}) {
                pause(Math.max(0, t0 + ms - System.currentTimeMillis()));
                say("%6dms %,12d %8.0fMB %10s", ms, redis.dbsize(), mb(redis), redis.get("lab05:{x" + (ms + 1) + "}:v"));
            }
        }
    }

    static double mb(RedisCommands<String, String> redis) {
        var m = Pattern.compile("used_memory:(\\d+)").matcher(redis.info("memory"));
        check(m.find(), "used_memory가 있어요");
        return Long.parseLong(m.group(1)) / 1048576.0;
    }
}
