package bike.map;

import bike.Circuit;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** 멀리서 본 지도. 조각마다 합계 숫자 하나씩, 지역 전체를 키 하나에 담아요. 10초까지는 그대로 써요. */
@Component
public class Wide {
    public record Sums(long at, Map<String, Integer> tiles) { }
    static final long FRESH = 10_000;
    private final StringRedisTemplate redis; private final JdbcClient db; private final Stations source;
    private final JsonMapper json = JsonMapper.builder().build(); private final Circuit circuit = new Circuit(5, 500);
    private final AtomicBoolean busy = new AtomicBoolean(); private final Map<String, Sums> near = new java.util.concurrent.ConcurrentHashMap<>();
    public Wide(StringRedisTemplate redis, JdbcClient db, Stations source) { this.redis = redis; this.db = db; this.source = source; }

    static String key(String tenant) { return "lab05:" + tenant + ":map:wide:v1"; }

    // #region sums
    public Sums sums(String tenant) {
        Sums s = near.get(tenant);
        if (fresh(s)) return s;
        String kept = circuit.call(() -> redis.opsForValue().get(key(tenant)));
        if (kept != null) near.put(tenant, s = json.readValue(kept, Sums.class));
        if (fresh(s) || s != null && !busy.compareAndSet(false, true)) return s;   // 남이 읽는 중이면 옛값
        try {
            Sums now = read(tenant); near.put(tenant, now);
            circuit.call(() -> { redis.opsForValue().set(key(tenant), json.writeValueAsString(now), Duration.ofMinutes(5)); return true; });
            return now;
        } finally { busy.set(false); }
    }
    // #endregion
    private static boolean fresh(Sums s) { return s != null && System.currentTimeMillis() - s.at() < FRESH; }
    private Sums read(String tenant) {
        long at = System.currentTimeMillis(); var tiles = new TreeMap<String, Integer>(); source.asked().increment();
        db.sql("""
                SELECT s.tile_id, COUNT(b.bike_id) FROM station s
                LEFT JOIN bike_place p ON p.tenant_id = s.tenant_id AND p.station_id = s.station_id
                LEFT JOIN bike b ON b.tenant_id = p.tenant_id AND b.bike_id = p.bike_id AND b.bike_state = 'AVAILABLE'
                WHERE s.tenant_id = ? GROUP BY s.tile_id
                """).param(tenant).query(r -> { tiles.put(r.getString(1), r.getInt(2)); });
        return new Sums(at, tiles);
    }
}
