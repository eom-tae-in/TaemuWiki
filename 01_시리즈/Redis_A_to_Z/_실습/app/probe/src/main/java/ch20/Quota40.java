package ch20;

import io.lettuce.core.ScriptOutputType;
import lab.*;

import java.util.*;

import static lab.Lab.*;

/** 한 사람이 40번을 한꺼번에 눌러요. 10초에 세 번까지만 받아야 해요. */
public class Quota40 {
    static final String QUOTA = Guard.script("quota.lua");

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            for (int i = 0; i < 40; i++) redis.set("lab05:{A:warm}:x" + i, "1");

            // #region naive
            var naive = together(40, () -> {
                String n = redis.get("lab05:{A:U1}:naive");
                if (n != null && Integer.parseInt(n) >= 3) return "거절";
                redis.incr("lab05:{A:U1}:naive");
                return "허용";
            });
            // #endregion
            say("읽고 나서 더하기:   허용 %2d, 거절 %2d", Collections.frequency(naive, "허용"), Collections.frequency(naive, "거절"));

            String key = "lab05:{A:U1}:q";
            List<Object> one = redis.eval(QUOTA, ScriptOutputType.MULTI, key);
            long end = redis.pexpiretime(key);
            var rest = together(39, () -> redis.<List<Object>>eval(QUOTA, ScriptOutputType.MULTI, key).get(0));
            boolean sameWindow = end == redis.pexpiretime(key);
            int yes = Collections.frequency(rest, "1") + (one.get(0).equals(1L) ? 1 : 0);
            say("스크립트 하나로:    허용 %2d, 거절 %2d, 끝나는 시각이 그대로인가: %s", yes, 40 - yes, sameWindow);
            check(sameWindow, "한 창 안에서 끝났어요"); check(3, yes, "세 번만");
            say("다른 사람 U2: %s, 다른 지역의 U1: %s", redis.eval(QUOTA, ScriptOutputType.MULTI, "lab05:{A:U2}:q"),
                    redis.eval(QUOTA, ScriptOutputType.MULTI, "lab05:{B:U1}:q"));
        }
    }
}
