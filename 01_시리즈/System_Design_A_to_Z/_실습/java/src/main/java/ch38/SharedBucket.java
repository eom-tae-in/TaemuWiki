package ch38;

import static lab.Lab.*;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 지역 A의 한도는 초당 100번, 한꺼번에 100번까지예요. 서버 세 대에 300번이 한꺼번에 와요. */
public class SharedBucket {
    // #region lua
    static final String TAKE = """
        local s = redis.call('HMGET', KEYS[1], 'left', 'at')
        local now = redis.call('TIME'); now = now[1] + now[2] / 1000000
        local size, rate = tonumber(ARGV[1]), tonumber(ARGV[2])
        local left = tonumber(s[1] or size)
        left = math.min(size, left + (now - tonumber(s[2] or now)) * rate)
        local ok = left >= 1
        if ok then left = left - 1 end
        redis.call('HSET', KEYS[1], 'left', left, 'at', now)
        redis.call('PEXPIRE', KEYS[1], math.ceil(size / rate * 2000))
        return ok and 1 or 0""";
    // #endregion
    static final class Local { double left = 100; long at = System.nanoTime();
        synchronized boolean take() { long now = System.nanoTime(); left = Math.min(100, left + (now - at) / 1e9 * 100); at = now; if (left < 1) return false; left--; return true; } }

    static int flood(java.util.function.IntPredicate take) throws Exception {
        var pass = new AtomicInteger(); try (var many = Executors.newFixedThreadPool(30)) { for (int i = 0; i < 300; i++) { int server = i % 3; many.submit(() -> { if (take.test(server)) pass.incrementAndGet(); }); } } return pass.get();
    }
    public static void main(String[] a) throws Exception {
        var client = RedisClient.create("redis://127.0.0.1:" + redisPort());
        List<RedisCommands<String, String>> redis = new ArrayList<>(); for (int i = 0; i < 3; i++) redis.add(client.connect().sync());
        redis.getFirst().flushall(); String sha = redis.getFirst().scriptLoad(TAKE);
        java.util.function.IntPredicate shared = s -> redis.get(s).<Long>evalsha(sha, ScriptOutputType.INTEGER, new String[] {"limit:A"}, "100", "100") == 1;
        flood(s -> redis.get(s).ping() != null);                                  // 데우기
        for (int turn = 0; turn < 2; turn++) { var local = List.of(new Local(), new Local(), new Local()); int n = flood(s -> local.get(s).take()); if (turn == 1) say("서버마다 따로        통과 %3d번", n); }
        Thread.sleep(2200); long t = System.nanoTime(); int n = flood(shared); double ms = (System.nanoTime() - t) / 1e6;
        say("Redis에 함께         통과 %3d번 (300번을 묻는 %.0fms 동안 조금 더 찼어요)", n, ms);
        var one = new ArrayList<Double>(); for (int i = 0; i < 2000; i++) { long s = System.nanoTime(); shared.test(0); one.add((System.nanoTime() - s) / 1e6); }
        say("한 번 묻는 데        가운데 %.2fms, p99 %.2fms", percentile(one, 50), percentile(one, 99)); client.shutdown(0, 0, TimeUnit.SECONDS); System.exit(0);
    }
}
