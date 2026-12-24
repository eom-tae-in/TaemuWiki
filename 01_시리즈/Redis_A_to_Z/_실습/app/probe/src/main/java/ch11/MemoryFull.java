package ch11;

import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.regex.Pattern;

import static lab.Lab.*;

/** 기준 사용량보다 512KiB만 더 허용하고 16KiB짜리 값 90개를 넣어, 정책마다 무엇이 사라지는지 봐요. */
public class MemoryFull {
    static final String VALUE = "x".repeat(16 * 1024), REV = "lab05:{A:B17}:rev";

    public static void main(String[] args) throws Exception {
        // 서버가 저마다 따로라서 여섯 실험을 한꺼번에 돌리고, 차례대로 보여 줘요
        var jobs = java.util.stream.Stream.<java.util.concurrent.Callable<String>>of(
                () -> run("noeviction", false, 0),
                () -> run("allkeys-lru", false, 0),
                () -> run("allkeys-lru", false, 150),
                () -> run("volatile-lru", false, 0),
                () -> run("volatile-lru", true, 150),
                () -> run("volatile-ttl", true, 0)).toList();
        try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            for (var f : pool.invokeAll(jobs)) say("%s", f.get());
        }
    }

    static String run(String policy, boolean ttl, int gapMs) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            redis.set(REV, "8");                                  // 기한 없는 버전 키
            redis.get("lab05:none");
            long base = info(redis, "memory", "used_memory");
            // #region limit
            redis.configSet("maxmemory-policy", policy);
            redis.configSet("maxmemory", "" + (base + 512 * 1024));
            // #endregion
            int refused = 0, firstRefused = 0;
            String reason = "";
            for (int i = 1; i <= 90; i++) {
                try {
                    String key = "lab05:{A:S" + i + "}:photo";
                    if (ttl) redis.set(key, VALUE, SetArgs.Builder.ex(1000 + i));
                    else redis.set(key, VALUE);
                } catch (RedisCommandExecutionException e) {
                    refused++;
                    reason = e.getMessage();
                    if (firstRefused == 0) firstRefused = i;
                }
                if (i > 1) redis.get("lab05:{A:S1}:photo");         // 첫 번째 것은 계속 읽어요
                if (gapMs > 0) pause(gapMs);
            }
            String told = "%-13s %s%s: 남은 사진 %d장, 쓰기 거절 %d번%s, 밀려난 키 %d개, 만료된 키 %d개\n".formatted(
                    policy, ttl ? "기한 있음" : "기한 없음", gapMs > 0 ? ", 0.15초마다 하나씩" : ", 몰아서",
                    redis.keys("lab05:{A:S*").size(), refused, refused > 0 ? "(" + firstRefused + "번째부터)" : "",
                    info(redis, "stats", "evicted_keys"), info(redis, "stats", "expired_keys"));
            told += "    늘 읽던 S1 %s, 기한 없는 버전 키 %s, 읽기 %s%s".formatted(
                    redis.exists("lab05:{A:S1}:photo") == 1 ? "남음" : "사라짐",
                    redis.exists(REV) == 1 ? "남음" : "사라짐", told(() -> redis.strlen("lab05:none") == 0 ? "됨" : "?"),
                    reason.isEmpty() ? "" : "\n    " + reason);
            if (policy.equals("noeviction")) check(refused > 0 && info(redis, "stats", "evicted_keys") == 0, "거절만 하고 밀어내지 않아요");
            if (policy.equals("allkeys-lru")) check(refused == 0 && info(redis, "stats", "evicted_keys") > 0, "밀어내고 받아요");
            if (policy.equals("volatile-lru") && !ttl) check(refused > 0, "후보가 없으면 거절해요");
            if (gapMs > 0) check(redis.exists("lab05:{A:S1}:photo") == 1, "천천히 넣으면 늘 읽던 것이 남아요");
            if (ttl) check(redis.exists(REV) == 1 && refused == 0, "기한 있는 것만 밀어내요");
            return told;
        }
    }

    static long info(RedisCommands<String, String> redis, String section, String name) {
        var m = Pattern.compile("(?m)^" + name + ":(\\d+)").matcher(redis.info(section));
        check(m.find(), name + "가 있어요");
        return Long.parseLong(m.group(1));
    }
}
