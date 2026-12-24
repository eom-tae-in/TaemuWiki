package study.approval;

import org.junit.jupiter.api.Nested;

import java.sql.*;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

class StoreContractTest {
    @Nested class 메모리_저장소 extends StoreContract {
        @Override protected ApprovalStore store() { return new MemoryStore(); }
    }
    @Nested class 관계형_DB extends StoreContract {
        @Override protected ApprovalStore store() throws SQLException { return new JdbcApprovalStore(newDatabase()); }
    }

    static Connection newDatabase() throws SQLException {
        Connection db = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID());
        try (var create = db.createStatement()) {
            create.execute("CREATE TABLE approval (idem_key VARCHAR(40) NOT NULL UNIQUE, bike_id VARCHAR(20) NOT NULL)");
        }
        return db;
    }

    static class MemoryStore implements ApprovalStore {
        final Map<String, String> rows = new HashMap<>();
        @Override public void save(String key, String bike) { if (rows.putIfAbsent(key, bike) != null) throw new DuplicateKey(key); }
        @Override public int count(String key) { return rows.containsKey(key) ? 1 : 0; }
    }
}
