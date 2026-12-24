package lab;

import java.sql.Connection;
import java.sql.SQLException;

/** 실습의 원본. 자전거의 지금 상태와 버전이 여기에 있어요. */
public class Bikes {
    public static final String TABLE = """
            CREATE TABLE bike (
                tenant_id VARCHAR(8) NOT NULL,
                bike_id VARCHAR(24) NOT NULL,
                bike_state VARCHAR(12) NOT NULL,
                version_no INTEGER NOT NULL,
                PRIMARY KEY (tenant_id, bike_id),
                CHECK (bike_state IN ('AVAILABLE', 'HELD')),
                CHECK (version_no >= 0)
            );
            INSERT INTO bike VALUES
                ('A','B17','AVAILABLE',7),
                ('A','B18','AVAILABLE',7),
                ('B','B17','AVAILABLE',7);
            """;

    /** 원본에서 읽은 한 순간. 글로 쓰면 7:AVAILABLE이에요. */
    public record Snap(int version, String state) {
        @Override public String toString() { return version + ":" + state; }
    }

    final Db db;
    public Bikes(Db db) { this.db = db; db.run(TABLE); }

    public Snap read(String tenant, String bike) {
        String[] r = db.one("SELECT version_no, bike_state FROM bike WHERE tenant_id = ? AND bike_id = ?", tenant, bike).split(" ");
        return new Snap(Integer.parseInt(r[0]), r[1]);
    }

    // #region approve
    /** 내가 본 버전이 그대로이고 빌릴 수 있을 때만 바꿔요. 바꾼 행의 수를 돌려줘요. */
    public static int approve(Connection c, String tenant, String bike, int seen)
            throws SQLException {
        return Db.update(c, """
                UPDATE bike
                SET bike_state = 'HELD', version_no = version_no + 1
                WHERE tenant_id = ? AND bike_id = ?
                  AND bike_state = 'AVAILABLE' AND version_no = ?
                """, tenant, bike, seen);
    }
    // #endregion

    public int approve(String tenant, String bike, int seen) {
        try (var c = db.source.getConnection()) { return approve(c, tenant, bike, seen); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }

    /** 실험용. 상태를 뒤집고 버전을 하나 올려요. */
    public Snap flip(String tenant, String bike) {
        db.update("UPDATE bike SET bike_state = IF(bike_state = 'HELD', 'AVAILABLE', 'HELD'), version_no = version_no + 1 WHERE tenant_id = ? AND bike_id = ?", tenant, bike);
        return read(tenant, bike);
    }
}
