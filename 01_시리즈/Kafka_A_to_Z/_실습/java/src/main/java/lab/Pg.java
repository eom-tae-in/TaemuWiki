package lab;

import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** 실습용 PostgreSQL. 실험마다 스키마(표를 담는 방)를 새로 만들어서 서로 섞이지 않아요. */
public final class Pg implements AutoCloseable {
    public static final String URL = local(Objects.requireNonNullElse(System.getenv("PG"), ""));
    public final String schema;
    private final boolean mine;

    static String local(String url) {
        if (!url.startsWith("jdbc:postgresql://127.0.0.1:")) throw new IllegalArgumentException("실습 DB의 주소가 없어요. ./db/start.sh 를 먼저 실행해요: '" + url + "'");
        return url;
    }

    /** 새 스키마를 만들고 db/ 폴더의 SQL 파일을 차례로 실행해요. */
    public Pg(String name, String... files) throws Exception {
        schema = name + "_" + Integer.toHexString(ThreadLocalRandom.current().nextInt(0x1000, 0x10000)); mine = true;
        try (var c = DriverManager.getConnection(URL); var s = c.createStatement()) { s.execute("CREATE SCHEMA " + schema); }
        for (String f : files) run(Files.readString(Path.of("db", f + ".sql")));
    }
    /** 다른 프로세스가 만든 스키마를 이어서 써요. */
    public static Pg of(String schema) { return new Pg(schema, false); }
    private Pg(String schema, boolean mine) { this.schema = schema; this.mine = mine; }

    public Connection open() throws SQLException { return DriverManager.getConnection(URL + "&currentSchema=" + schema); }

    /** 문장 하나를 바로 커밋하면서 실행해요. 바뀐 줄 수를 돌려줘요. */
    public int run(String sql, Object... args) throws SQLException { try (var c = open()) { return run(c, sql, args); } }
    /** 열려 있는 연결에서 실행해요. 커밋은 연결의 주인이 해요. */
    public static int run(Connection c, String sql, Object... args) throws SQLException {
        try (var s = c.prepareStatement(sql)) { for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]); s.execute(); return Math.max(0, s.getUpdateCount()); }
    }
    /** 줄마다 칸을 빈칸으로 이어요. */
    public List<String> rows(String sql, Object... args) throws SQLException { try (var c = open()) { return rows(c, sql, args); } }
    public static List<String> rows(Connection c, String sql, Object... args) throws SQLException {
        try (var s = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]);
            var out = new ArrayList<String>();
            try (var r = s.executeQuery()) {
                while (r.next()) { var row = new StringJoiner(" "); for (int i = 1; i <= r.getMetaData().getColumnCount(); i++) row.add(String.valueOf(r.getObject(i))); out.add(row.toString()); }
            }
            return out;
        }
    }
    public long number(String sql, Object... args) throws SQLException { return Long.parseLong(rows(sql, args).get(0)); }

    public interface Work<T> { T in(Connection c) throws Exception; }
    /** 트랜잭션 하나로 묶어요. 예외가 나면 모두 되돌려요. */
    public <T> T tx(Work<T> work) throws Exception {
        try (var c = open()) {
            c.setAutoCommit(false);
            try { T out = work.in(c); c.commit(); return out; } catch (Exception e) { c.rollback(); throw e; }
        }
    }

    @Override public void close() throws Exception { if (mine) run("DROP SCHEMA " + schema + " CASCADE"); }
}
