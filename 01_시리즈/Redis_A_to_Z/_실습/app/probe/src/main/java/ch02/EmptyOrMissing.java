package ch02;

import lab.Lab;

import static lab.Lab.*;

/** 빈 문자열과 없는 키가 CLI와 자바에서 어떻게 보이는지 견줘요. */
public class EmptyOrMissing {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            redis.set("lab05:{A:S1}:notice", "");
            for (var key : new String[]{"lab05:{A:S1}:notice", "lab05:{A:S2}:notice"}) {
                String value = redis.get(key);
                say("%s", key);
                say("  redis-cli --no-raw GET: %s", lab.cli("--no-raw", "GET", key));
                say("  redis-cli --raw GET:    [%s]", lab.cli("--raw", "GET", key));
                say("  자바 get():             %s", value == null ? "null" : "\"" + value + "\" (길이 " + value.length() + ")");
                say("  EXISTS %d, STRLEN %d", redis.exists(key), redis.strlen(key));
            }
            // #region wrong
            String notice = redis.get("lab05:{A:S1}:notice");
            boolean wrong = notice == null || notice.isEmpty();   // 결함: "공지 없음"도 미스로 봐요
            boolean right = notice == null;                       // 없는 키만 미스예요
            // #endregion
            say("빈 공지를 미스로 볼까요? 섞은 판단 %s, 나눈 판단 %s", wrong, right);
            check(true, wrong, "섞은 판단"); check(false, right, "나눈 판단");
        }
    }
}
