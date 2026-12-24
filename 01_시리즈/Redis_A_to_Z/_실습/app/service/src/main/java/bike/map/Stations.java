package bike.map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.atomic.LongAdder;

/** 원본에서 지도 조각을 읽어요. 몇 번 물었는지도 세요. 캐시가 원본을 얼마나 지키는지는 이 숫자로 봐요. */
@Component
public class Stations {
    private final NamedParameterJdbcTemplate db;
    private final LongAdder asked = new LongAdder();
    public Stations(NamedParameterJdbcTemplate db) { this.db = db; }
    public LongAdder asked() { return asked; }

    public Map<String, List<Place>> places(String tenant, Collection<String> tiles) {
        var out = new HashMap<String, List<Place>>(); for (String t : tiles) out.put(t, new ArrayList<>());
        asked.increment();
        db.query("""
                SELECT tile_id, station_id, station_name, lat, lon FROM station
                WHERE tenant_id = :tenant AND tile_id IN (:tiles) ORDER BY station_id
                """, with(tenant, tiles), r -> { out.get(r.getString(1)).add(new Place(r.getString(2), r.getString(3), r.getDouble(4), r.getDouble(5))); });
        return out;
    }

    // #region counts
    /** 조각 여럿의 수량을 SQL 하나로. 수량은 따로 적지 않고 자전거 표에서 세요. */
    public Map<String, Counts> counts(String tenant, Collection<String> tiles) {
        long at = System.currentTimeMillis();            // 읽기 "전" 시각이에요
        var out = new HashMap<String, Counts>();
        for (String t : tiles) out.put(t, new Counts(at, new TreeMap<>()));
        asked.increment();
        db.query("""
                SELECT s.tile_id, s.station_id, COUNT(b.bike_id)
                FROM station s
                LEFT JOIN bike_place p
                  ON p.tenant_id = s.tenant_id AND p.station_id = s.station_id
                LEFT JOIN bike b
                  ON b.tenant_id = p.tenant_id AND b.bike_id = p.bike_id
                 AND b.bike_state = 'AVAILABLE'
                WHERE s.tenant_id = :tenant AND s.tile_id IN (:tiles)
                GROUP BY s.tile_id, s.station_id
                """, with(tenant, tiles),
                r -> { out.get(r.getString(1)).bikes().put(r.getString(2), r.getInt(3)); });
        return out;
    }
    // #endregion
    private static MapSqlParameterSource with(String tenant, Collection<String> tiles) { return new MapSqlParameterSource("tenant", tenant).addValue("tiles", tiles); }
}
