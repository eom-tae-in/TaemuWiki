package ch20;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.util.*;

import static lab.Lab.*;

/** 똑같이 도착한 열 번의 요청을 네 방법으로 세요. 한도는 1초에 세 번이에요. */
public class FourWays {
    static final int[] AT = {650, 950, 970, 1020, 1060, 1100, 1700, 1740, 1780, 2100};
    static final String SLIDING = Guard.script("sliding.lua"), BUCKET = Guard.script("bucket.lua");
    interface Way { boolean ok(RedisCommands<String, String> r, int n); }

    // #region boundary
    /** 시계의 1초마다 새 창. 키 이름에 창의 번호를 넣어요. */
    static boolean boundary(RedisCommands<String, String> r) {
        String key = "lab05:{A:U1}:w:" + System.currentTimeMillis() / 1000;
        long n = r.incr(key);
        if (n == 1) r.pexpire(key, 2000);         // 못 보내도 다음 창은 다른 키예요
        return n <= 3;
    }
    // #endregion
    /** 첫 요청부터 1초. */
    static final String FIRST = """
            local n = redis.call("INCR", KEYS[1])
            if n == 1 then redis.call("PEXPIRE", KEYS[1], 1000) end
            if n > 3 then return 0 end
            return 1
            """;

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            var ways = new LinkedHashMap<String, Way>();
            ways.put("시계에 맞춘 창", (r, n) -> boundary(r));
            ways.put("첫 요청부터의 창", (r, n) -> yes(r, FIRST, "first"));
            ways.put("이동 시간창", (r, n) -> yes(r, SLIDING, "log", "3", "1000", "req-" + n));
            ways.put("토큰 버킷", (r, n) -> yes(r, BUCKET, "bucket", "3", "3"));
            ways.values().forEach(w -> { w.ok(redis, -1); });                    // 스크립트를 미리 데워요
            pause(1200); redis.flushall();
            say("%s %s   허용  1초 안에 가장 많이", pad("도착(ms)", 16), String.join(" ", Arrays.stream(AT).mapToObj(t -> String.format("%4d", t)).toList()));
            var out = new ArrayList<String>();
            for (var way : ways.entrySet()) {
                redis.flushall();
                long start = (System.currentTimeMillis() / 1000 + 1) * 1000;     // 다음 초에 맞춰 시작해요
                var ok = new ArrayList<Integer>(); var line = new StringBuilder();
                for (int i = 0; i < AT.length; i++) {
                    pause(Math.max(0, start + AT[i] - System.currentTimeMillis()));
                    boolean y = way.getValue().ok(redis, i);
                    if (y) ok.add(AT[i]);
                    line.append(y ? "    O" : "    X");
                }
                int most = 0;
                for (int a : ok) most = Math.max(most, (int) ok.stream().filter(b -> b >= a && b < a + 1000).count());
                say("%s%s   %d번   %d번", pad(way.getKey(), 16), line, ok.size(), most);
                out.add(way.getKey() + most);
            }
            check(List.of("시계에 맞춘 창6", "첫 요청부터의 창5", "이동 시간창3", "토큰 버킷5"), out, "네 방법의 몰림");

            say("한도를 1,000번으로 늘려 가득 채우면, 한 사람이 쓰는 메모리");
            for (int i = 0; i < 1000; i++) { redis.eval(SLIDING, ScriptOutputType.INTEGER, new String[]{"lab05:{A:U9}:log"}, "1000", "60000", "req-" + i); redis.incr("lab05:{A:U9}:count"); }
            redis.eval(BUCKET, ScriptOutputType.INTEGER, new String[]{"lab05:{A:U9}:bucket"}, "1000", "10");
            say("   횟수만 세기 %,d바이트, 이동 시간창 %,d바이트, 토큰 버킷 %,d바이트", redis.memoryUsage("lab05:{A:U9}:count"),
                    redis.memoryUsage("lab05:{A:U9}:log"), redis.memoryUsage("lab05:{A:U9}:bucket"));
        }
    }
    static boolean yes(RedisCommands<String, String> r, String script, String name, String... args) {
        Long n = r.eval(script, ScriptOutputType.INTEGER, new String[]{"lab05:{A:U1}:" + name}, args);
        return n == 1;
    }
}
