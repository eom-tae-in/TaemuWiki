package moduta;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 반납. 자기가 빌린 그 확보(번호)만 풀 수 있어요. 승인 이력은 지우지 않아요. */
@Component
public class Returns {
    private final JdbcClient jdbc;
    Returns(JdbcClient jdbc) { this.jdbc = jdbc; }
    // #region release
    @Transactional
    public boolean release(String tenantId, String riderId, String bikeId, int heldVersion) {
        return jdbc.sql("""
                UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1
                WHERE tenant_id = :t AND bike_id = :b
                  AND bike_state = 'HELD' AND version_no = :v
                  AND EXISTS (SELECT 1 FROM approval a
                      WHERE a.tenant_id = bike.tenant_id AND a.bike_id = bike.bike_id
                        AND a.held_version = :v AND a.rider_id = :r)
                """).param("t", tenantId).param("b", bikeId).param("v", heldVersion)
                .param("r", riderId).update() == 1;       // false면 이미 끝난 확보예요
    }
    // #endregion
}
