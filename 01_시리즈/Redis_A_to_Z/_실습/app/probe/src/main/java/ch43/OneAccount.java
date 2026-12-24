package ch43;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static lab.Lab.*;

/** 앱은 A와 B의 자료를 모두 읽을 수 있는 계정 하나로 붙어요. A 지역 직원이 B 지역 자전거를 물으면 누가 막나요? */
public class OneAccount {
    // #region staff
    record Staff(String name, String region) { }          // 로그인한 사람. 주소창이 아니라 세션에서 와요

    static String loose(RedisCommands<String, String> redis,
                        Staff who, String region, String bike) {
        return redis.get("lab05:{" + region + ":" + bike + "}:status");
    }

    static String strict(RedisCommands<String, String> redis,
                         Staff who, String region, String bike) {
        if (!who.region().equals(region) || !bike.matches("[A-Z]\\d{1,5}"))
            return "403 볼 수 없는 자료예요";              // Redis에 묻기 전에
        return redis.get("lab05:{" + region + ":" + bike + "}:status");
    }
    // #endregion
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            for (String r : List.of("A", "B")) lab.cmd().set("lab05:{" + r + ":B17}:status", r + "의 자전거");
            byte[] b = new byte[16]; new SecureRandom().nextBytes(b); String key = HexFormat.of().formatHex(b);
            lab.cli("ACL", "SETUSER", "app", "on", ">" + key, "~lab05:*", "resetchannels", "-@all", "+get");
            var client = RedisClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(lab.port).withAuthentication("app", key).build()); var redis = client.connect().sync();
            var kim = new Staff("직원 1", "A");
            say("A 지역 직원이 A/B17을 봄");
            say("   권한 검사 없음: %s", loose(redis, kim, "A", "B17")); say("   권한 검사 있음: %s", strict(redis, kim, "A", "B17"));
            say("A 지역 직원이 주소를 고쳐 B/B17을 봄");
            say("   권한 검사 없음: %s", loose(redis, kim, "B", "B17")); say("   권한 검사 있음: %s", strict(redis, kim, "B", "B17"));
            client.shutdown(0, 0, TimeUnit.SECONDS);
        }
    }
}
