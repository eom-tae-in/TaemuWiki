package ch42;

import ch40.Times;
import com.github.benmanes.caffeine.cache.*;
import com.zaxxer.hikari.*;
import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 지도는 Redis를 쓰고, 반납은 DB만 써요. Redis가 멈추면 반납은 괜찮을까요? */
public class Chain {
    static final int WORKERS = 40, MAPS = 250, RETURNS = 40;          // 일하는 스레드, 초마다 오는 지도와 반납
    static final int BEFORE = 2, STOP = 5, AFTER = 3;                 // 멈추기 전, 멈춘 동안, 풀린 뒤(초)

    static HikariDataSource db; static RedisCommands<String, String> redis;

    static String heavyMap(int id) { return query("SELECT CONCAT('map', ?), SLEEP(0.15)", id); }   // 150ms짜리 집계를 흉내 내요
    static String query(String sql, Object arg) {
        try (var c = db.getConnection()) { return Db.rows(c, sql, arg).getFirst(); }
        catch (java.sql.SQLException e) { throw new IllegalStateException(e); }
    }

    // #region plain
    static String plain(int id) {
        String v = null;
        try { v = redis.get("lab05:map:" + id); }
        catch (RedisException e) { /* 원본으로 */ }
        return v != null ? v : heavyMap(id);
    }
    // #endregion

    // #region guarded
    static final Breaker breaker = new Breaker(5, 500);               // 다섯 번 잇달아 실패하면 0.5초 쉬어요
    static final Semaphore seats = new Semaphore(4);                  // 지도가 쓸 수 있는 DB 자리
    static final Cache<Integer, String> old = Caffeine.newBuilder()   // 마지막으로 본 값
            .maximumSize(1_000).expireAfterWrite(Duration.ofMinutes(5)).build();

    static String guarded(int id) {
        String v = breaker.call(() -> redis.get("lab05:map:" + id));  // 쉬는 중이면 묻지 않고 null
        if (v == null && seats.tryAcquire()) {
            try { v = heavyMap(id); } finally { seats.release(); }
        }
        if (v != null) { old.put(id, v); return v; }
        v = old.getIfPresent(id);
        return v != null ? "옛값 " + v : "잠시 뒤에 다시 보여 드려요";
    }
    // #endregion

    record Done(int second, boolean map, String kind, long ns) { }

    static void run(String title, java.util.function.IntFunction<String> map, Lab lab) throws Exception {
        for (int i = 0; i < 300; i++) redis.setex("lab05:map:" + i, 60, "map" + i); for (int i = 0; i < 300; i += 3) old.put(i, "map" + i);
        var all = new ConcurrentLinkedQueue<Done>(); var mostWaiting = new AtomicInteger(); var workers = Executors.newFixedThreadPool(WORKERS);
        int seconds = BEFORE + STOP + AFTER, each = MAPS + RETURNS; long start = System.nanoTime(); var random = new Random(42);
        var watch = Thread.ofPlatform().daemon().start(() -> { while (!workers.isShutdown()) { mostWaiting.accumulateAndGet(db.getHikariPoolMXBean().getThreadsAwaitingConnection(), Math::max); pause(5); } });
        Thread.ofPlatform().daemon().start(() -> { pause(BEFORE * 1000); sh("docker", "pause", lab.container); pause(STOP * 1000); sh("docker", "unpause", lab.container); });
        for (int i = 0; i < seconds * each; i++) {
            long due = start + i * (1_000_000_000L / each); int second = i / each, id = random.nextInt(300); boolean isMap = i % each % (each / RETURNS) != 0;
            for (long left; (left = due - System.nanoTime()) > 0; ) Thread.sleep(0, (int) Math.min(999_999, left));
            workers.execute(() -> {
                String kind;
                try { String v = isMap ? map.apply(id) : query("SELECT CONCAT('ok', ?), SLEEP(0.002)", id); kind = v.startsWith("옛값") ? "옛값" : v.startsWith("잠시") ? "안내" : "성공"; }
                catch (RuntimeException e) { kind = "실패"; }
                long ns = System.nanoTime() - due; all.add(new Done(second, isMap, ns > 1_000_000_000L ? "늦음" : kind, ns));       // 1초 넘으면 사용자는 떠났어요
            });
        }
        workers.shutdown(); boolean ended = workers.awaitTermination(4, TimeUnit.SECONDS); workers.shutdownNow();
        int maps = (int) java.util.stream.IntStream.range(0, each).filter(i -> i % (each / RETURNS) != 0).count();
        say("%s", title);
        for (int part = 0; part < 3; part++) {
            int from = part == 0 ? 0 : part == 1 ? BEFORE : BEFORE + STOP, to = part == 0 ? BEFORE : part == 1 ? BEFORE + STOP : seconds;
            say("   %s 반납 %s   지도 %s", pad(List.of("멈추기 전", "멈춘 동안", "풀린 뒤").get(part), 10), tell(all, false, from, to, (to - from) * (each - maps)), tell(all, true, from, to, (to - from) * maps));
        }
        say("   DB 연결을 기다린 사람이 가장 많을 때 %d명", mostWaiting.get());
    }
    static String tell(Collection<Done> all, boolean map, int from, int to, int sent) {
        var in = all.stream().filter(d -> d.map == map && d.second >= from && d.second < to).toList(); double each = 100.0 / Math.max(in.size(), sent);
        long fresh = in.stream().filter(d -> d.kind.equals("성공")).count(), old = in.stream().filter(d -> d.kind.equals("옛값")).count(), less = in.stream().filter(d -> d.kind.equals("안내")).count();
        return "제때 답함 %5.1f%%%s".formatted(each * (fresh + old + less), old + less > 0 ? " (옛값 %.0f%%, 안내 %.0f%%)".formatted(each * old, each * less) : "");
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var made = Db.mysql("rd42a", 2)) {
            for (int k = 0; k < 3; k++) {
                var h = new HikariConfig(); h.setJdbcUrl(made.url); h.setUsername("root"); h.setPassword("lab"); h.setMaximumPoolSize(10); h.setMinimumIdle(10); h.setConnectionTimeout(1_000);
                db = new HikariDataSource(h);
                var uri = RedisURI.create("127.0.0.1", lab.port); if (k > 0) uri.setTimeout(Duration.ofMillis(100));
                var client = RedisClient.create(uri); redis = client.connect().sync();
                run(k == 0 ? "기본값 그대로 (명령 하나를 60초까지 기다림)" : k == 1 ? "0.1초만 기다리고 모두 DB로" : "0.1초, 차단기, 지도의 DB 자리 4개, 없으면 옛값", k < 2 ? Chain::plain : Chain::guarded, lab);
                client.shutdown(0, 0, TimeUnit.SECONDS); db.close();
            }
        }
    }
}
