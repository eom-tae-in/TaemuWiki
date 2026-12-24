package moduta;

import java.util.Optional;

/** 26장: DB 표로 만든 임대. 번호(fence_no)는 이 표만 내주고, 되돌리지 않아요. */
class Leases {
    final Db db; Leases(Db db) { this.db = db; }

    // #region take
    /** 비었거나 끝난 임대만 가져가요. 가져갈 때마다 번호가 하나 커져요. */
    Optional<Long> take(String owner, int seconds) {
        return db.tx.execute(s -> {
            int taken = db.jdbc.sql("""
                    UPDATE job_lease
                    SET owner_id = ?, fence_no = fence_no + 1, expires_at =
                        CURRENT_TIMESTAMP(6) + INTERVAL '%d' SECOND
                    WHERE tenant_id = 'A' AND job_id = 'J1'
                      AND expires_at <= CURRENT_TIMESTAMP(6)
                    """.formatted(seconds)).param(owner).update();
            if (taken == 0) return Optional.empty();
            return Optional.of(fence());                 // 내가 잠근 행이라 내 번호
        });
    }
    // #endregion

    long fence() { return db.jdbc.sql("SELECT fence_no FROM job_lease WHERE job_id = 'J1'").query(Long.class).single(); }
    boolean mine(long fence) { return db.jdbc.sql("SELECT COUNT(*) FROM job_lease WHERE job_id = 'J1' AND fence_no = ? AND expires_at > CURRENT_TIMESTAMP(6)").param(fence).query(Integer.class).single() == 1; }

    // #region free
    /** 내가 받은 번호일 때만 놓아요. 번호는 그대로 두고 기한만 끝내요. */
    int free(String owner, long fence) {
        return db.jdbc.sql("""
                UPDATE job_lease SET expires_at = CURRENT_TIMESTAMP(6)
                WHERE tenant_id = 'A' AND job_id = 'J1'
                  AND owner_id = ? AND fence_no = ?
                """).params(owner, fence).update();
    }
    // #endregion
    int freeAnyone() { return db.jdbc.sql("UPDATE job_lease SET expires_at = CURRENT_TIMESTAMP(6) WHERE tenant_id = 'A' AND job_id = 'J1'").update(); }

    // #region save
    /** 저장하는 자리가 번호를 직접 견줘요. */
    int save(long token, String result) {
        return db.jdbc.sql("""
                UPDATE job_result SET result_text = ?, last_fence = ?
                WHERE tenant_id = 'A' AND job_id = 'J1' AND last_fence < ?
                """).params(result, token, token).update();
    }
    // #endregion
    int saveBlind(String result) { return db.jdbc.sql("UPDATE job_result SET result_text = ? WHERE tenant_id = 'A' AND job_id = 'J1'").param(result).update(); }
    String saved() { return db.jdbc.sql("SELECT last_fence, result_text FROM job_result WHERE job_id = 'J1'").query((r, i) -> r.getLong(1) + "·" + r.getString(2)).single(); }
}
