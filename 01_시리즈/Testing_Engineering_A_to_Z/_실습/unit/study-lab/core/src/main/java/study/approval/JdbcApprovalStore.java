package study.approval;

import java.sql.*;

/** 관계형 DB에 저장해요. 중복은 유일 제약이 막아요. */
public class JdbcApprovalStore implements ApprovalStore {
    private final Connection db;
    public JdbcApprovalStore(Connection db) { this.db = db; }

    // #region jdbc
    @Override public void save(String key, String bike) {
        try (var insert = db.prepareStatement("INSERT INTO approval (idem_key, bike_id) VALUES (?, ?)")) {
            insert.setString(1, key);
            insert.setString(2, bike);
            insert.executeUpdate();
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new DuplicateKey(key);                 // DB의 말을 우리 약속의 말로 바꿔요
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }
    // #endregion

    @Override public int count(String key) {
        try (var select = db.prepareStatement("SELECT COUNT(*) FROM approval WHERE idem_key = ?")) {
            select.setString(1, key);
            try (var rows = select.executeQuery()) { rows.next(); return rows.getInt(1); }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }
}
