package kit;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/** 실험이 함께 쓰는 작은 도구. 본문의 코드에는 이 이름들이 그대로 나와요. */
public final class Kit {
    private Kit() { }

    /** 한 줄 보여 주기. */
    public static void say(String format, Object... args) { System.out.println(args.length == 0 ? format : String.format(format, args)); }

    /** 한글은 두 칸으로 세서 왼쪽에 맞춰요. */
    public static String pad(Object value, int width) {
        String s = String.valueOf(value);
        int w = s.codePoints().map(c -> c >= 0x1100 && c != 0x2192 && c != 0x2190 && !(c >= 0x2010 && c <= 0x2BFF) ? 2 : 1).sum();
        return s + " ".repeat(Math.max(0, width - w));
    }

    public static void row(int[] widths, Object... cells) {
        var line = new StringBuilder();
        for (int i = 0; i < cells.length; i++) line.append(i < widths.length ? pad(cells[i], widths[i]) : cells[i]);
        say(line.toString().stripTrailing());
    }

    /** 버려도 되는 메모리 DB. 이름이 같으면 같은 DB예요. */
    public static Connection h2(String name) {
        return open("jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=2000");
    }

    /** ./box up pg로 켠 PostgreSQL. */
    public static Connection pg() {
        String url = System.getenv("PG_URL");
        if (url == null) { System.err.println("PostgreSQL이 없어요. 먼저 ./box up pg"); System.exit(2); }
        return open(url);
    }

    public static Connection open(String url) {
        try { return DriverManager.getConnection(url); } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    /** SQL 여러 문장을 차례로. */
    public static void sql(Connection c, String... statements) {
        for (String s : statements) try (var st = c.createStatement()) { st.execute(s); } catch (SQLException e) { throw new Sql(e); }
    }

    public static int write(Connection c, String sql, Object... args) {
        try (var p = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            return p.executeUpdate();
        } catch (SQLException e) { throw new Sql(e); }
    }

    /** 줄마다 칸을 " | "로 이은 글. */
    public static List<String> rows(Connection c, String sql, Object... args) {
        try (var p = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            var out = new ArrayList<String>();
            try (var rs = p.executeQuery()) {
                while (rs.next()) {
                    var cells = new ArrayList<String>();
                    for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) cells.add(rs.getString(i));
                    out.add(String.join(" | ", cells));
                }
            }
            return out;
        } catch (SQLException e) { throw new Sql(e); }
    }

    public static String one(Connection c, String sql, Object... args) { var r = rows(c, sql, args); return r.isEmpty() ? null : r.getFirst(); }

    /** 됐으면 값을, 아니면 "실패: 까닭"을 돌려줘요. */
    public static String attempt(Callable<?> work) {
        try { return String.valueOf(work.call()); }
        catch (Throwable e) { return "실패: " + reason(e); }
    }

    public static String reason(Throwable e) {
        String m = e.getMessage() == null ? "" : e.getMessage().lines().findFirst().orElse("");
        return e instanceof Sql ? m : e.getClass().getSimpleName() + (m.isEmpty() ? "" : ": " + m);
    }

    public static void nap(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** SQL 오류를 까닭 한 줄로. state는 SQLSTATE예요. */
    public static final class Sql extends RuntimeException {
        public final String state;
        Sql(SQLException e) { super(e.getMessage().replaceFirst("; SQL statement:[\\s\\S]*", "").replaceFirst("^ERROR: ", ""), e); state = e.getSQLState(); }
    }
}
