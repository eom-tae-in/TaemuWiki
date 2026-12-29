import java.time.LocalTime;
import java.util.concurrent.*;

/** 지도에 보여 줄 수량과, 커밋된 일을 나중에 알리는 일꾼이에요. 승인은 이 값을 절대 보지 않아요. */
class MapView {
    static final long TTL = Long.parseLong(System.getenv().getOrDefault("MAP_TTL", "3000"));
    record Seen(long count, long at) {}
    static final ConcurrentHashMap<String, Seen> cache = new ConcurrentHashMap<>();

    // region map
    static String read(String tenant) throws Exception {
        Seen s = cache.get(tenant);
        boolean hit = s != null && System.currentTimeMillis() - s.at < TTL;
        if (!hit) {                                                                  // 없거나 오래됐을 때만 DB에 물어봐요
            var c = Pebble.pool.take();
            try { s = new Seen(Long.parseLong(Approve.row(c, "select count(*) from bike where tenant_id = ? and status = 'AVAILABLE'", tenant).get(0)), System.currentTimeMillis()); }
            finally { Pebble.pool.add(c); }
            cache.put(tenant, s);
        }
        return "{\"available\":" + s.count + ",\"age_ms\":" + (System.currentTimeMillis() - s.at) + ",\"from\":\"" + (hit ? "cache" : "db") + "\"}";
    }
    // endregion

    // region relay
    /** 알릴 일을 하나씩 꺼내 통계를 늘리고, '이 프로세스의' 지도 캐시를 비워요. 보냄 표시와 통계는 같은 커밋이에요 */
    static void startRelay() {
        Thread.ofPlatform().daemon().name("relay").start(() -> {
            while (true) try {
                Thread.sleep(Long.parseLong(System.getenv("RELAY")));
                var c = Pebble.pool.take();
                try {
                    c.setAutoCommit(false);
                    var e = Approve.row(c, "select event_id, tenant_id, bike_id, request_id, round(extract(epoch from clock_timestamp() - created_at) * 1000) from outbox where sent_at is null order by event_id limit 1 for update skip locked");
                    if (e != null) {
                        Approve.run(c, "insert into rental_stats values (?, 1) on conflict (tenant_id) do update set held = rental_stats.held + 1", e.get(1));
                        Approve.run(c, "update outbox set sent_at = clock_timestamp() where event_id = ?::bigint", e.get(0));
                        cache.remove(e.get(1));
                        System.out.println(LocalTime.now().toString().substring(0, 12) + " " + Pebble.name + " " + e.get(3) + " 알림 " + e.get(0) + "번: " + e.get(1) + "/" + e.get(2) + " 확보됨. 통계 +1, 지도 캐시 비움. 남긴 지 " + e.get(4) + "ms 뒤");
                    }
                    c.commit();
                } finally { c.setAutoCommit(true); Pebble.pool.add(c); }
            } catch (Exception e) { System.out.println("알림 실패, 다음에 다시: " + e.getMessage()); }
        });
    }
    // endregion
}
