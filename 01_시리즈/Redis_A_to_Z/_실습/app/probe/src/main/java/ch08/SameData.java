package ch08;

import io.lettuce.core.ScriptOutputType;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.regex.Pattern;

import static lab.Lab.*;

/** 대여소 만 곳의 같은 정보를 네 가지 모양으로 담고, 서버 전체의 메모리가 얼마나 늘었는지 재요. */
public class SameData {
    static final int N = 10_000;

    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            say("대여소 %,d곳: 이름, 자전거 수, 거치대 수", N);
            row(redis, "키 하나에 JSON 문자열", """
                    redis.call('SET','lab05:{A:S'..i..'}:info','{"name":"Station-'..i..'","available":2,"capacity":15}')""");
            row(redis, "키 하나에 Hash", """
                    redis.call('HSET','lab05:{A:S'..i..'}:info','name','Station-'..i,'available',2,'capacity',15)""");
            row(redis, "항목마다 키 하나(3만 개)", """
                    redis.call('SET','lab05:{A:S'..i..'}:name','Station-'..i)
                    redis.call('SET','lab05:{A:S'..i..'}:available',2)
                    redis.call('SET','lab05:{A:S'..i..'}:capacity',15)""");
            row(redis, "Hash에 65바이트 메모를 더하면", """
                    redis.call('HSET','lab05:{A:S'..i..'}:info','name','Station-'..i,'available',2,'capacity',15,
                               'memo',string.rep('m',65))""");
            row(redis, "같은 메모가 64바이트면", """
                    redis.call('HSET','lab05:{A:S'..i..'}:info','name','Station-'..i,'available',2,'capacity',15,
                               'memo',string.rep('m',64))""");

            say("");
            say("필드 수가 경계를 넘을 때 Hash 하나의 크기 (값은 모두 2바이트쯤)");
            for (int fields : new int[]{511, 512, 513, 514}) {
                redis.del("lab05:{A}:one");
                redis.eval("for i=1,tonumber(ARGV[1]) do redis.call('HSET',KEYS[1],'S'..i,i%16) end",
                        ScriptOutputType.STATUS, new String[]{"lab05:{A}:one"}, "" + fields);
                say("  필드 %d개: %-10s %,7d바이트", fields, redis.objectEncoding("lab05:{A}:one"), redis.memoryUsage("lab05:{A}:one"));
            }
        }
    }

    static void row(RedisCommands<String, String> redis, String name, String body) {
        redis.flushall();
        long before = used(redis);
        redis.eval("for i=1," + N + " do\n" + body + "\nend", ScriptOutputType.STATUS);
        long grew = used(redis) - before;
        String key = "lab05:{A:S1234}:" + (redis.exists("lab05:{A:S1234}:info") == 1 ? "info" : "name");
        say("  %-28s %5.2fMB, 한 곳에 %3d바이트 (%s)", name, grew / 1048576.0, grew / N, redis.objectEncoding(key));
    }

    static long used(RedisCommands<String, String> redis) {
        var m = Pattern.compile("used_memory:(\\d+)").matcher(redis.info("memory"));
        check(m.find(), "used_memory가 있어요");
        return Long.parseLong(m.group(1));
    }
}
