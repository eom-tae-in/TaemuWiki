package ch11;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.regex.Pattern;

import static lab.Lab.*;

/** 키를 지웠는데 운영체제가 보는 메모리는 바로 줄지 않아요. */
public class Fragmented {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            show(redis, "처음");
            redis.eval("for i=1,400000 do redis.call('SET','lab05:{x'..i..'}:v',string.rep('x',200)) end", ScriptOutputType.STATUS);
            show(redis, "40만 개 넣음");
            redis.eval("for i=1,400000 do if i%10>0 then redis.call('DEL','lab05:{x'..i..'}:v') end end", ScriptOutputType.STATUS);
            pause(1500);
            show(redis, "열에 아홉을 지움");
            for (int i = 0; i < 3; i++) lab.connect();
            show(redis, "연결 3개 더함");
        }
    }

    static void show(RedisCommands<String, String> redis, String when) {
        pause(200);
        String m = redis.info("memory");
        say("%-12s 쓰는 메모리 %5.0fMB, 운영체제가 준 메모리(RSS) %5.0fMB, 비율 %.1f, 연결이 쓰는 것 %,dKB", when,
                num(m, "used_memory") / 1048576.0, num(m, "used_memory_rss") / 1048576.0,
                num(m, "used_memory_rss") / (double) num(m, "used_memory"), num(m, "mem_clients_normal") / 1024);
    }

    static long num(String info, String name) {
        var m = Pattern.compile("(?m)^" + name + ":(\\d+)").matcher(info);
        check(m.find(), name + "가 있어요");
        return Long.parseLong(m.group(1));
    }
}
