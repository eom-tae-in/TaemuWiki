package lab;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.*;
import java.util.*;

/** 실험마다 되풀이되는 준비를 모아 뒀어요. 실험에서 바꾸는 값은 숨기지 않고 그 실험의 코드에 적어요. */
public final class Lab {
    private Lab() {}

    public static void say(String format, Object... args) { System.out.printf(Locale.ROOT, format + "%n", args); }

    /** 한글은 두 칸으로 세어 오른쪽을 채워요. 표를 줄 맞출 때 써요. */
    public static String pad(String s, int width) { int w = s.codePoints().map(c -> c >= 0x1100 ? 2 : 1).sum(); return s + " ".repeat(Math.max(1, width - w)); }

    static String env(String name, String how) {
        String v = System.getenv(name);
        if (v == null || !v.contains("127.0.0.1") && !v.matches("\\d+")) throw new IllegalStateException(name + "이 없어요. 먼저 " + how);
        return v;
    }
    public static String pgUrl() { return env("PG_URL", "./box up pg"); }
    public static int redisPort() { return Integer.parseInt(env("REDIS_PORT", "./box up redis")); }
    public static String s3Url() { return env("S3_URL", "./box up s3"); }
    public static String kafka() { return env("KAFKA", "./box up kafka"); }

    /** 새 연결 하나. 연결마다 다른 손님이라고 생각하면 돼요. */
    public static Connection open() throws SQLException { return DriverManager.getConnection(pgUrl()); }

    public static HikariDataSource pool(int size) {
        var c = new HikariConfig();
        c.setJdbcUrl(pgUrl()); c.setMaximumPoolSize(size); c.setMinimumIdle(size); c.setConnectionTimeout(30_000);
        return new HikariDataSource(c);
    }

    /** 쓰는 문장. 바뀐 줄 수를 돌려줘요. */
    public static int write(Connection c, String sql, Object... args) throws SQLException {
        try (var s = fill(c.prepareStatement(sql), args)) { return s.executeUpdate(); }
    }
    /** 여러 문장을 한꺼번에. 표를 만들 때 써요. */
    public static void script(Connection c, String sql) throws SQLException { try (var s = c.createStatement()) { s.execute(sql); } }

    /** 첫 줄 첫 칸. 없으면 null이에요. */
    @SuppressWarnings("unchecked")
    public static <T> T one(Connection c, String sql, Object... args) throws SQLException {
        try (var s = fill(c.prepareStatement(sql), args); var r = s.executeQuery()) { return r.next() ? (T) r.getObject(1) : null; }
    }
    /** 모든 줄. 칸은 " | "로 이어요. */
    public static List<String> rows(Connection c, String sql, Object... args) throws SQLException {
        try (var s = fill(c.prepareStatement(sql), args); var r = s.executeQuery()) {
            var out = new ArrayList<String>();
            while (r.next()) {
                var cells = new ArrayList<String>();
                for (int i = 1; i <= r.getMetaData().getColumnCount(); i++) cells.add(String.valueOf(r.getObject(i)));
                out.add(String.join(" | ", cells));
            }
            return out;
        }
    }
    static PreparedStatement fill(PreparedStatement s, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]);
        return s;
    }

    /** 순서대로 세운 값에서 p% 자리의 값(가장 가까운 순위). 표본이 적으면 끝자리는 크게 흔들려요. */
    public static double percentile(List<Double> values, double p) {
        var v = values.stream().sorted().toList();
        return v.get(Math.max(0, (int) Math.ceil(p / 100 * v.size()) - 1));
    }
    public static double mean(List<Double> values) { return values.stream().mapToDouble(d -> d).average().orElse(Double.NaN); }

    public static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }

    /** 문장을 진짜로 돌리고 DB가 적은 실행 기록에서 읽은 페이지(8KB) 수와 시간을 꺼내요. */
    public record Plan(long pages, double ms, String text) {
        public boolean uses(String word) { return text.contains(word); }
    }
    public static Plan plan(Connection c, String sql) throws SQLException {
        String text = null;
        for (int i = 0; i < 3; i++) text = String.join("\n", rows(c, "EXPLAIN (ANALYZE, BUFFERS, COSTS OFF) " + sql));     // 세 번째 값. 앞의 둘은 데우기
        var buffers = java.util.regex.Pattern.compile("Buffers: shared (?:hit=(\\d+))?\\s?(?:read=(\\d+))?").matcher(text); long pages = 0;
        if (buffers.find()) for (int g = 1; g <= 2; g++) if (buffers.group(g) != null) pages += Long.parseLong(buffers.group(g));
        var time = java.util.regex.Pattern.compile("Execution Time: ([0-9.]+) ms").matcher(text); time.find();
        return new Plan(pages, Double.parseDouble(time.group(1)), text);
    }
}
