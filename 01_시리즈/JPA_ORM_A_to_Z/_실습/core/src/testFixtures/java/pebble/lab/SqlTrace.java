package pebble.lab;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * JDBC 경계에서 실제로 일어난 일을 순서대로 적어 두는 기록장이에요.
 * JdbcSpy가 채우고, 테스트가 읽어요. 검증용 SQL은 verify(...)로 감싸서 업무 SQL 집계에서 빼요.
 */
public final class SqlTrace {

    public static final class Event {
        public final String thread = Thread.currentThread().getName();
        public final String kind;
        public final String sql;
        public final List<String> binds;
        public final boolean verification = VERIFYING.get();
        public volatile Integer rows;
        public volatile String error;

        Event(String kind, String sql, List<String> binds) {
            this.kind = kind;
            this.sql = sql;
            this.binds = binds;
        }

        public boolean isSql() { return sql != null; }

        @Override public String toString() { return format(this); }
    }

    private static final List<Event> EVENTS = new ArrayList<>();
    private static final ThreadLocal<Boolean> VERIFYING = ThreadLocal.withInitial(() -> false);

    private SqlTrace() {}

    /** 켜 두면 SQL을 실행할 때 어떤 계층을 거쳐 왔는지 호출 스택을 남겨요(2장). */
    public static volatile boolean keepStack = false;
    public static volatile List<String> lastStack = List.of();

    static Event add(String kind, String sql, List<String> binds) {
        if (keepStack && sql != null) {
            lastStack = StackWalker.getInstance().walk(frames -> frames
                    .map(f -> f.getClassName() + "." + f.getMethodName()).toList());
        }
        Event e = new Event(kind, sql, binds);
        synchronized (EVENTS) { EVENTS.add(e); }
        return e;
    }

    public static void clear() { synchronized (EVENTS) { EVENTS.clear(); } }

    /** 업무 SQL과 트랜잭션 이벤트. 검증용은 빼요. */
    public static List<Event> events() {
        synchronized (EVENTS) { return EVENTS.stream().filter(e -> !e.verification).toList(); }
    }

    public static List<Event> all() { synchronized (EVENTS) { return List.copyOf(EVENTS); } }

    /** 실행 횟수예요. count("select"), count("update"), count("commit")처럼 써요. */
    public static long count(String kind) {
        return events().stream().filter(e -> e.kind.equalsIgnoreCase(kind)).count();
    }

    /** SQL 실행 횟수 전체. 배치는 executeBatch 한 번을 1로 세요. */
    public static long sqlCount() { return events().stream().filter(Event::isSql).count(); }

    public static <T> T verify(Supplier<T> check) {
        boolean before = VERIFYING.get();
        VERIFYING.set(true);
        try { return check.get(); } finally { VERIFYING.set(before); }
    }

    /** 사람이 읽을 기록: SQL과 commit, rollback, savepoint만 남겨요. */
    public static String dump() { return dump(false); }

    public static String dump(boolean withConnections) {
        StringBuilder out = new StringBuilder();
        int no = 0;
        for (Event e : events()) {
            if (!withConnections && e.kind.startsWith("connection")) continue;
            out.append(String.format("%2d  ", ++no)).append(format(e)).append('\n');
        }
        return no == 0 ? "(SQL 없음)\n" : out.toString();
    }

    static String format(Event e) {
        StringBuilder s = new StringBuilder();
        if (!e.isSql()) {
            s.append('[').append(e.kind).append(']');
        } else {
            s.append(pretty(e.sql));
            if (!e.binds.isEmpty()) s.append("\n      바인딩 ").append(String.join(" | ", e.binds));
            if (e.rows != null) {
                s.append(e.binds.isEmpty() ? "\n      " : "  ").append("→ ")
                 .append(e.kind.equals("select") ? "읽은 행 " : "바뀐 행 ").append(e.rows);
            }
        }
        if (e.error != null) s.append("\n      실패: ").append(e.error);
        return s.toString();
    }

    /** 긴 SQL은 절마다 줄을 바꿔서 보여 줘요. SQL 내용은 바꾸지 않아요. */
    static String pretty(String sql) {
        String one = sql.replaceAll("\\s+", " ").trim();
        if (one.length() <= 88) return one;
        return one.replaceAll("(?i) (from|where|left join|join|order by|group by|having|union all|values|set|limit|offset|for update|on duplicate) ",
                        "\n      $1 ")
                  .replaceAll("(?i) (for update.*|for share.*)$", "\n      $1");
    }

    static String kindOf(String sql) {
        String s = sql.stripLeading().toLowerCase(Locale.ROOT);
        if (s.startsWith("/*")) s = s.substring(s.indexOf("*/") + 2).stripLeading();
        int cut = 0;
        while (cut < s.length() && Character.isLetter(s.charAt(cut))) cut++;
        String word = s.substring(0, cut);
        return word.equals("with") ? "select" : word;
    }
}
