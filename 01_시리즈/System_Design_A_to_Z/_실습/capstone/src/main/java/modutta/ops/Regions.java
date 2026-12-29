package modutta.ops;

import modutta.shared.*;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** 운영 화면의 문. 요청이 말한 지역을 이 사람이 볼 수 있는지 매번 확인하고, 결과를 적어 둬요. */
@Component
class Regions {
    private final JdbcClient db;
    Regions(JdbcClient db) { this.db = db; }

    // #region open
    /** 통과한 지역만 돌려줘요. 뒤의 모든 SQL은 이 값을 조건으로 써요. */
    String open(Caller who, String region, String action) {
        boolean ok = who.role() == Caller.Role.OPERATOR
            && (who.tenant().equals(region) || lent(who, region));
        if (ok) return region;
        write(who, region, action, false, 0);                 // 거절된 시도도 남겨요
        if (who.role() != Caller.Role.OPERATOR)
            throw new Problem(HttpStatus.FORBIDDEN,
                "operators-only", "운영자만 볼 수 있어요", "ASK_OPERATOR");
        throw new Problem(HttpStatus.NOT_FOUND,               // 있는지 없는지도 말하지 않아요
            "region-not-found", "그런 지역이 없어요", "CHECK_REGION");
    }
    private boolean lent(Caller who, String region) {         // 지금 살아 있는 위임이 있나
        return db.sql("""
            SELECT EXISTS (SELECT 1 FROM delegations
             WHERE holder = ? AND tenant_id = ? AND until_at > now() AND revoked_at IS NULL)""")
            .params(who.tenant() + ":" + who.user(), region).query(Boolean.class).single();
    }
    // #endregion
    void write(Caller who, String region, String action, boolean allowed, int rows) {
        db.sql("INSERT INTO access_log(actor, tenant_id, action, allowed, row_count, trace) VALUES (?, ?, ?, ?, ?, ?)")
            .params(who.tenant() + ":" + who.user(), region, action, allowed, rows, MDC.get("trace")).update();
    }
}
