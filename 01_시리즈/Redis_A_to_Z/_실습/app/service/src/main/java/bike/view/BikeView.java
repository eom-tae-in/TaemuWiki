package bike.view;

import bike.Bike;
import bike.Circuit;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 자전거 한 대의 화면. 표시용이라 조금 늦을 수 있어요. 빌려도 되는지는 여기서 정하지 않아요. */
@Component
public class BikeView {
    private final SharedCache cache; private final JdbcClient db; private final Circuit circuit = new Circuit(5, 500);
    public BikeView(SharedCache cache, JdbcClient db) { this.cache = cache; this.db = db; }

    // #region look
    /** 없는 자전거면 null. 캐시도 원본도 답이 없으면 예외예요. */
    public Bike look(String tenant, String bike) {
        Bike kept = circuit.call(() -> cache.read(tenant, bike));
        if (kept != null) return kept;
        Bike now = source(tenant, bike);
        if (now != null) circuit.call(() -> keep(now));     // 못 담아도 답은 이미 있어요
        return now;
    }
    private String keep(Bike b) {
        String said = cache.fill(b);                        // 옛것이면 guard.lua가 버려요
        if (!said.equals("NEED_REBUILD")) return said;
        cache.seed(b);                                      // 버전 기억부터 다시 세우고
        return cache.changed(source(b.tenant(), b.id()));   // 그사이의 변경을 따라잡아요
    }
    // #endregion

    public Bike source(String tenant, String bike) throws DataAccessException {
        return db.sql("SELECT version_no, bike_state FROM bike WHERE tenant_id = ? AND bike_id = ?").params(tenant, bike)
                .query((r, n) -> new Bike(tenant, bike, r.getInt(1), r.getString(2))).optional().orElse(null);
    }
}
