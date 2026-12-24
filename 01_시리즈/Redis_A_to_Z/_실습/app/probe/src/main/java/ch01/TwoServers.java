package ch01;

import lab.Lab;

import java.util.HashMap;

import static lab.Lab.*;

/** 서버 두 대가 저마다 들고 있는 Map과, 함께 보는 Redis를 견줘요. Map 둘은 서버 두 대의 모형이에요. */
public class TwoServers {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            var serverA = new HashMap<String, String>();
            var serverB = new HashMap<String, String>();
            String key = "lab05:{A:B17}:view";
            serverA.put(key, "7:AVAILABLE"); serverB.put(key, "7:AVAILABLE"); redis.set(key, "7:AVAILABLE");

            serverA.put(key, "8:HELD");                        // 대여 요청은 A 서버로 왔어요
            say("서버 안의 Map: A가 보는 값 %s, B가 보는 값 %s", serverA.get(key), serverB.get(key));
            redis.set(key, "8:HELD");
            say("공유 Redis:    A가 보는 값 %s, B가 보는 값 %s", redis.get(key), redis.get(key));
            check("7:AVAILABLE", serverB.get(key), "B의 Map은 옛값이어야 해요");

            serverA.clear();                                   // A 서버를 다시 켰어요
            say("A 서버를 다시 켠 뒤: Map %s, Redis %s", serverA.get(key), redis.get(key));
        }
    }
}
