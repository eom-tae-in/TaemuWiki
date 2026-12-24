package ch16;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.time.Duration;

import static lab.Lab.*;

/** 원본과 캐시, 두 곳에 써야 해요. 둘째 쓰기가 실패하면 무엇이 남나요? */
public class SecondWrite {
    static final String KEY = "lab05:{A:B17}:info";

    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd16", 4)) {
            var bikes = new Bikes(db);
            for (String way : new String[]{"캐시 어사이드: DB 저장, 캐시 지우기", "라이트 스루: DB 저장, 캐시 저장", "캐시부터 저장, DB 저장 실패"}) {
                db.run("UPDATE bike SET bike_state='AVAILABLE', version_no=7");
                try (var lab = Lab.redis(); var road = new Relay(lab.port, 0)) {
                    var redis = through(road.port());
                    redis.setex(KEY, 60, "7:AVAILABLE");
                    String told = told(() -> {
                        if (way.startsWith("캐시부터")) {
                            redis.setex(KEY, 60, "8:HELD");
                            db.update("UPDATE bike SET bike_state='BROKEN' WHERE tenant_id='A' AND bike_id='B17'");   // 규칙에 걸려 실패해요
                        } else {
                            bikes.approve("A", "B17", 7);
                            road.refuse(true); road.cut();                      // 여기서 Redis로 가는 길이 끊겨요
                            if (way.startsWith("캐시 어")) redis.del(KEY); else redis.setex(KEY, 60, "8:HELD");
                        }
                        return "성공";
                    });
                    say("%s", way);
                    say("   사용자에게: %s", told);
                    say("   원본 %s, 캐시 %s (남은 시간 %s초)", bikes.read("A", "B17"), lab.cli("GET", KEY), lab.cli("TTL", KEY));
                }
            }
            db.run("UPDATE bike SET bike_state='AVAILABLE', version_no=7");
            try (var lab = Lab.redis()) {                                       // 라이트 비하인드
                var redis = lab.cmd();
                // #region behind
                redis.setex(KEY, 60, "8:HELD");                                 // 캐시에 쓰고
                redis.rpush("lab05:{A}:todo", "B17 8 HELD");                    // DB에 쓸 일을 줄에 세우고
                String told = "성공";                                            // 바로 답해요
                // #endregion
                sh("docker", "kill", lab.container);                            // DB로 옮기기 전에 Redis가 죽어요
                say("라이트 비하인드: 캐시 저장, 나중에 DB 저장");
                say("   사용자에게: %s", told);
                say("   원본 %s, 캐시 %s, 옮길 줄 %s", bikes.read("A", "B17"), "사라짐", "사라짐");
                check(7, bikes.read("A", "B17").version(), "원본은 모르는 채예요");
            }
        }
    }

    static RedisCommands<String, String> through(int port) {
        var client = RedisClient.create(RedisURI.builder().withHost("127.0.0.1").withPort(port).withTimeout(Duration.ofMillis(300)).build());
        client.setOptions(ClientOptions.builder().disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS).build());
        return client.connect().sync();
    }
}
