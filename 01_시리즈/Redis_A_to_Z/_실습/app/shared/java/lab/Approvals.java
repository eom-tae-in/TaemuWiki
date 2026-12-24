package lab;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.concurrent.atomic.AtomicInteger;

/** 대여 승인. 자전거를 바꾸는 일과 승인 기록을 한 트랜잭션에 담아요. 같은 요청이 다시 오면 처음 답을 돌려줘요. */
public class Approvals {
    public static final String TABLES = """
            CREATE TABLE bike (
                tenant_id VARCHAR(8) NOT NULL,
                bike_id VARCHAR(24) NOT NULL,
                bike_state VARCHAR(12) NOT NULL,
                version_no INTEGER NOT NULL,
                PRIMARY KEY (tenant_id, bike_id),
                CHECK (bike_state IN ('AVAILABLE','HELD')),
                CHECK (version_no >= 1)
            );
            INSERT INTO bike VALUES
                ('A', 'B17', 'AVAILABLE', 7), ('A', 'B18', 'AVAILABLE', 7), ('B', 'B17', 'AVAILABLE', 7);
            CREATE TABLE approval (
                tenant_id VARCHAR(8) NOT NULL,
                approval_id VARCHAR(24) NOT NULL,
                rider_id VARCHAR(24) NOT NULL,
                operation_name VARCHAR(16) NOT NULL,
                idem_key VARCHAR(64) NOT NULL,
                bike_id VARCHAR(24) NOT NULL,
                held_version INTEGER NOT NULL,
                PRIMARY KEY (tenant_id, approval_id),
                UNIQUE (tenant_id, rider_id, operation_name, idem_key),
                UNIQUE (tenant_id, bike_id, held_version),
                FOREIGN KEY (tenant_id, bike_id) REFERENCES bike (tenant_id, bike_id)
            );
            """;
    /** 사용자에게 주는 답. id와 version은 승인됐을 때만 있어요. */
    public record Answer(int status, String id, int version, String why) {
        @Override public String toString() { return id == null ? status + " " + why : status + " " + id + " 버전 " + version; }
        static Answer no(int status, String why) { return new Answer(status, null, 0, why); }
    }

    final Db db;
    final AtomicInteger ids = new AtomicInteger();
    public Approvals(Db db) { this.db = db; }
    /** 실습에서는 읽기 쉽게 R1, R2로 매겨요. 운영에서는 겹치지 않는 번호(UUID 등)를 써요. */
    protected String newId() { return "R" + ids.incrementAndGet(); }

    // #region approve
    public Answer approve(String tenant, String rider, String key, String bike)
            throws SQLException {
        try (var c = db.source.getConnection()) {
            c.setAutoCommit(false);
            Answer before = find(c, tenant, rider, key, bike);   // 1. 이미 끝난 요청인가
            if (before != null) return undo(c, before);
            Integer seen = lookAt(c, tenant, bike);              // 2. 원본의 조건으로 바꾸기
            if (seen != null && Bikes.approve(c, tenant, bike, seen) == 1) try {
                var done = new Answer(201, newId(), seen + 1, null);
                record(c, tenant, rider, key, bike, done);       // 3. 기록도 같은 트랜잭션에
                c.commit();
                return done;
            } catch (SQLIntegrityConstraintViolationException same) { }   // 남이 먼저 끝냈어요
            c.rollback();                                        // 4. 되돌리고 다시 봐요
            before = find(c, tenant, rider, key, bike);
            if (before == null) before = Answer.no(409, "BIKE_UNAVAILABLE");
            return undo(c, before);
        }
    }
    // #endregion

    // #region find
    /** 이 요청으로 이미 승인된 것이 있으면 그때의 답을 돌려줘요. */
    Answer find(Connection c, String tenant, String rider, String key, String bike)
            throws SQLException {
        var r = Db.rows(c, """
                SELECT approval_id, held_version, bike_id FROM approval
                WHERE tenant_id = ? AND rider_id = ?
                  AND operation_name = 'APPROVE' AND idem_key = ?
                """, tenant, rider, key);
        if (r.isEmpty()) return null;
        String[] a = r.getFirst().split(" ");
        return a[2].equals(bike) ? new Answer(201, a[0], Integer.parseInt(a[1]), null)
                                 : Answer.no(409, "KEY_REUSED");   // 같은 번호, 다른 자전거
    }
    // #endregion

    private static Answer undo(Connection c, Answer a) throws SQLException { c.rollback(); return a; }

    private static void record(Connection c, String tenant, String rider, String key, String bike, Answer a) throws SQLException {
        Db.update(c, "INSERT INTO approval VALUES (?,?,?,'APPROVE',?,?,?)", tenant, a.id(), rider, key, bike, a.version());
    }

    Integer lookAt(Connection c, String tenant, String bike) throws SQLException {
        var r = Db.rows(c, "SELECT version_no FROM bike WHERE tenant_id = ? AND bike_id = ? AND bike_state = 'AVAILABLE'", tenant, bike);
        return r.isEmpty() ? null : Integer.valueOf(r.getFirst());
    }

    public int count() { return Integer.parseInt(db.one("SELECT COUNT(*) FROM approval")); }
}
