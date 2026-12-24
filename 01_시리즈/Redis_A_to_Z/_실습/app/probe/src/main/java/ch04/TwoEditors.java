package ch04;

import lab.Lab;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 같은 대여소를 JSON 한 덩어리로 둘 때와 Hash로 둘 때, 동시에 고치면 무엇이 달라지는지 봐요. */
public class TwoEditors {
    static final ObjectMapper JSON = new ObjectMapper();

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            String json = "lab05:{A:S1}:json", hash = "lab05:{A:S1}:info";

            // 두 서버가 서로 다른 항목을 고쳐요
            redis.set(json, "{\"available\":2,\"notice\":\"없음\"}");
            // #region lost
            var mine = (ObjectNode) JSON.readTree(redis.get(json));     // 가 서버가 읽음
            var yours = (ObjectNode) JSON.readTree(redis.get(json));    // 나 서버도 읽음
            mine.put("available", 1);
            redis.set(json, JSON.writeValueAsString(mine));             // 가: 한 대 나감
            yours.put("notice", "공사 중");
            redis.set(json, JSON.writeValueAsString(yours));            // 나: 공지만 바꿨다고 생각함
            // #endregion
            say("JSON 통째로: %s", redis.get(json));
            check(redis.get(json).contains("\"available\":2"), "나 서버가 가 서버의 변경을 덮어요");

            redis.hset(hash, Map.of("available", "2", "notice", "없음"));
            redis.hincrby(hash, "available", -1);
            redis.hset(hash, "notice", "공사 중");
            say("Hash 필드씩:  available %s, notice %s", redis.hget(hash, "available"), redis.hget(hash, "notice"));

            // 백 명이 한 번씩 반납해요
            redis.set(json, "{\"available\":0}");
            together(100, () -> {
                var one = (ObjectNode) JSON.readTree(redis.get(json));
                one.put("available", one.get("available").asInt() + 1);
                return redis.set(json, JSON.writeValueAsString(one));
            });
            redis.hset(hash, "available", "0");
            together(100, () -> redis.hincrby(hash, "available", 1));
            say("반납 100번 뒤: JSON %s, Hash {\"available\":%s}", redis.get(json), redis.hget(hash, "available"));
            check("100", redis.hget(hash, "available"), "HINCRBY는 하나도 잃지 않아요");

            // 두 필드의 합이 늘 15여야 하는데, 나눠 쓰면 중간이 보여요
            say("");
            say("자전거와 빈 자리의 합이 15가 아닌 채로 읽힌 횟수(읽기 5,000번)");
            say("  HSET 두 번으로 나눠 쓰기, HGETALL로 읽기: %d번", torn(lab, false, true));
            say("  HSET 한 번에 두 필드,    HGETALL로 읽기: %d번", torn(lab, true, true));
            say("  HSET 한 번에 두 필드,    HGET 두 번으로 읽기: %d번", torn(lab, true, false));
        }
    }

    static int torn(Lab lab, boolean together, boolean oneRead) throws Exception {
        String key = "lab05:{A:S2}:info";
        var w = lab.connect().sync();
        var r = lab.connect().sync();
        w.hset(key, Map.of("bikes", "5", "docks", "10"));
        var stop = new java.util.concurrent.atomic.AtomicBoolean();
        var writer = Thread.ofVirtual().start(() -> {
            for (int i = 0; !stop.get(); i++) {
                String bikes = "" + i % 16, docks = "" + (15 - i % 16);
                // #region torn
                if (together) w.hset(key, Map.of("bikes", bikes, "docks", docks));   // 명령 하나
                else {
                    w.hset(key, "bikes", bikes);                                     // 이 사이에
                    w.hset(key, "docks", docks);                                     // 누가 읽으면?
                }
                // #endregion
            }
        });
        var bad = new AtomicInteger();
        for (int i = 0; i < 5000; i++) {
            int bikes, docks;
            if (oneRead) {
                var all = r.hgetall(key);
                bikes = Integer.parseInt(all.get("bikes")); docks = Integer.parseInt(all.get("docks"));
            } else {
                bikes = Integer.parseInt(r.hget(key, "bikes")); docks = Integer.parseInt(r.hget(key, "docks"));
            }
            if (bikes + docks != 15) bad.incrementAndGet();
        }
        stop.set(true); writer.join();
        if (together && oneRead) check(0, bad.get(), "명령 하나로 쓰고 하나로 읽으면 중간이 안 보여요");
        else check(bad.get() > 0, "나눠 하면 중간이 보여요");
        return bad.get();
    }
}
