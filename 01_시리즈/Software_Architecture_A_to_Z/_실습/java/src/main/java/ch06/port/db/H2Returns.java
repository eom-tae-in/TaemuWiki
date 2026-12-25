package ch06.port.db;

import ch06.port.app.Returns;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class H2Returns implements Returns {
    private final String url;

    public H2Returns(String url) {
        this.url = url;
        run("CREATE TABLE IF NOT EXISTS returned(rental VARCHAR(9) PRIMARY KEY, at_ms BIGINT)");
    }

    public boolean closeOnce(String rental, long at) {
        return run("MERGE INTO returned t USING (VALUES('%s', %d)) v(r, a) ON t.rental = v.r WHEN NOT MATCHED THEN INSERT VALUES(v.r, v.a)".formatted(rental, at)) == 1;
    }

    private int run(String sql) {
        try (Connection c = DriverManager.getConnection(url); var s = c.createStatement()) { return s.executeUpdate(sql); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }
}
