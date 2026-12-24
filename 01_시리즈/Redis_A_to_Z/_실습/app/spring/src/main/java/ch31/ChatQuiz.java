package ch31;

import io.lettuce.core.api.StatefulConnection;
import lab.Lab;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.lettuce.LettucePoolingClientConfiguration;
import org.springframework.data.redis.core.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 연습문제 31: 채팅방 14개가 풀 8개를 나눠 써요. 다른 일은 얼마나 기다리나요? */
public class ChatQuiz {
    static long tenths(long from) { return Math.round((System.nanoTime() - from) / 1e8); }
    static String seconds(long tenths) { return tenths < 2 ? "바로" : tenths / 10 + "초 뒤"; }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var pool = Executors.newCachedThreadPool()) {
            var eight = new GenericObjectPoolConfig<StatefulConnection<?, ?>>(); eight.setMaxTotal(8);   // 스프링 부트의 기본값과 같아요
            var f = OneConnection.factory(lab.port, LettucePoolingClientConfiguration.builder().poolConfig(eight).build());
            var redis = new StringRedisTemplate(f); redis.opsForValue().set("k", "v");
            long t = System.nanoTime(); var rooms = new ArrayList<Future<Long>>();
            for (int i = 0; i < 14; i++) { String room = "room:" + i; rooms.add(pool.submit(() -> { redis.opsForList().leftPop(room, Duration.ofSeconds(1)); return tenths(t); })); }
            pause(200);
            say("기다리는 방: %d개", lab.cli("CLIENT", "LIST").lines().filter(l -> l.contains("cmd=blpop")).count());
            long g = System.nanoTime(); redis.opsForValue().get("k"); say("GET의 답: %s", seconds(tenths(g)));
            long m = System.nanoTime();
            redis.execute(new SessionCallback<>() { @Override public <K, V> Object execute(RedisOperations<K, V> ops) throws DataAccessException { ops.multi(); return ops.exec(); } });
            say("MULTI와 EXEC의 답: %s", seconds(tenths(m)));
            var ends = new TreeMap<Long, Integer>(); for (var r : rooms) ends.merge(r.get() / 10, 1, Integer::sum);
            say("방마다 돌아온 때(초=방 수): %s", ends);
            f.destroy();
        }
    }
}
