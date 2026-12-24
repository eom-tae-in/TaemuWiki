package ch03;

import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static lab.Lab.*;

/** 한 연결이 무거운 명령을 하는 동안, 다른 연결의 가벼운 GET이 얼마나 기다리는지 재요. */
public class SlowNeighbor {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            redis.set("lab05:{A:B17}:small", "7:AVAILABLE");
            // 키 50만 개와, 멤버가 50만 개인 집합 하나
            redis.eval("for i=1,500000 do redis.call('SET','lab05:{x'..i..'}:v','1') end", io.lettuce.core.ScriptOutputType.STATUS);
            redis.eval("for i=1,500000 do redis.call('SADD',KEYS[1],'member-'..i) end", io.lettuce.core.ScriptOutputType.STATUS, "lab05:{A}:huge");
            say("준비: 키 %,d개, 집합 멤버 %,d개", redis.dbsize(), redis.scard("lab05:{A}:huge"));

            measure(lab, "조용할 때", null);
            measure(lab, "KEYS lab05:none:*", c -> c.keys("lab05:none:*"));
            measure(lab, "SMEMBERS 50만 개", c -> c.smembers("lab05:{A}:huge"));
            measure(lab, "DEL 50만 개짜리 집합", c -> c.del("lab05:{A}:huge"));
            redis.eval("for i=1,500000 do redis.call('SADD',KEYS[1],'member-'..i) end", io.lettuce.core.ScriptOutputType.STATUS, "lab05:{A}:huge");
            measure(lab, "UNLINK 50만 개짜리 집합", c -> c.unlink("lab05:{A}:huge"));
        }
    }

    interface Work { Object run(RedisCommands<String, String> c); }

    static void measure(Lab lab, String name, Work heavy) throws Exception {
        var light = lab.connect().sync();
        for (int i = 0; i < 300; i++) light.get("lab05:{A:B17}:small");
        // #region measure
        List<Long> took = new ArrayList<>();
        CompletableFuture<?> neighbor = heavy == null ? null
                : CompletableFuture.runAsync(() -> { pause(50); heavy.run(lab.connect().sync()); });
        long end = System.nanoTime() + 600_000_000L;             // 0.6초 동안 계속 GET
        while (System.nanoTime() < end) {
            long t = System.nanoTime();
            light.get("lab05:{A:B17}:small");
            took.add(System.nanoTime() - t);
        }
        // #endregion
        if (neighbor != null) neighbor.get();
        took.sort(null);
        lab.cmd().configResetstat();
        say("%-24s GET %,6d번, 가운데 %.2f ms, 99%% %.2f ms, 가장 느림 %.1f ms", name, took.size(),
                took.get(took.size() / 2) / 1e6, took.get(took.size() * 99 / 100) / 1e6, took.getLast() / 1e6);
    }
}
