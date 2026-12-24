package lab;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 실습용 MySQL 8.4. 컨테이너 하나를 함께 쓰고, 실험마다 새 데이터베이스를 만들었다 지워요. */
public final class Db implements AutoCloseable {
    static final String NAME = "redis-atoz-mysql", IMAGE = "mysql:8.4.13";
    public final HikariDataSource source;
    public final String url, schema;

    private final boolean mine;

    private Db(String schema, int pool, boolean mine) {
        int port = port();
        this.schema = schema; this.mine = mine;
        String root = "jdbc:mysql://127.0.0.1:" + port + "/?allowPublicKeyRetrieval=true&sslMode=DISABLED";
        if (mine) try (var c = DriverManager.getConnection(root, "root", "lab"); var s = c.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + schema);
            s.execute("CREATE DATABASE " + schema);
        } catch (SQLException e) { throw new IllegalStateException(e); }
        this.url = root.replace("/?", "/" + schema + "?");
        var h = new HikariConfig();
        h.setJdbcUrl(url); h.setUsername("root"); h.setPassword("lab");
        h.setMaximumPoolSize(pool); h.setMinimumIdle(pool);
        this.source = new HikariDataSource(h);
    }

    public static Db mysql(String schema, int pool) { return new Db(schema, pool, true); }
    public static Db mysql(String schema) { return new Db(schema, 10, true); }
    /** 다른 프로세스가 만든 데이터베이스에 붙어요. 닫아도 지우지 않아요. */
    public static Db attach(String schema) { return new Db(schema, 2, false); }

    /** 켜져 있지 않으면 켜고, 준비될 때까지 기다려요. */
    public static synchronized int port() {
        if (Lab.sh("docker", "ps", "-q", "-f", "name=^" + NAME + "$").isBlank()) {
            Lab.sh("docker", "run", "-d", "--rm", "--name", NAME, "--tmpfs", "/var/lib/mysql",
                    "-e", "MYSQL_ROOT_PASSWORD=lab", "-p", "127.0.0.1::3306", IMAGE);
        }
        String bound = Lab.sh("docker", "port", NAME, "3306/tcp").lines().findFirst().orElseThrow();
        int port = Integer.parseInt(bound.substring(bound.lastIndexOf(':') + 1));
        for (int i = 0; i < 240; i++) {
            try (var c = DriverManager.getConnection("jdbc:mysql://127.0.0.1:" + port
                    + "/?allowPublicKeyRetrieval=true&sslMode=DISABLED", "root", "lab")) { return port; }
            catch (SQLException e) { Lab.pause(250); }
        }
        throw new IllegalStateException("MySQL이 준비되지 않았어요");
    }

    /** SQL 파일이나 글을 ;로 나눠 실행해요. */
    public Db run(String script) {
        try (var c = source.getConnection(); var s = c.createStatement()) {
            for (String one : script.split(";\\s*(?:\\R|$)")) if (!one.isBlank()) s.execute(one);
        } catch (SQLException e) { throw new IllegalStateException(e); }
        return this;
    }

    public int update(String sql, Object... args) {
        try (var c = source.getConnection()) { return update(c, sql, args); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public static int update(Connection c, String sql, Object... args) throws SQLException {
        try (var p = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            return p.executeUpdate();
        }
    }

    /** 줄마다 칸을 " "로 이어 돌려줘요. */
    public List<String> rows(String sql, Object... args) {
        try (var c = source.getConnection()) { return rows(c, sql, args); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public static List<String> rows(Connection c, String sql, Object... args) throws SQLException {
        try (var p = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            var out = new ArrayList<String>();
            try (var r = p.executeQuery()) {
                while (r.next()) {
                    var row = new StringBuilder();
                    for (int i = 1; i <= r.getMetaData().getColumnCount(); i++) row.append(i > 1 ? " " : "").append(r.getString(i));
                    out.add(row.toString());
                }
            }
            return out;
        }
    }

    public String one(String sql, Object... args) {
        var r = rows(sql, args);
        return r.isEmpty() ? null : r.getFirst();
    }

    @Override public void close() {
        source.close();
        if (mine) try (var c = DriverManager.getConnection(url.replace("/" + schema + "?", "/?"), "root", "lab"); var s = c.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + schema);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }
}
