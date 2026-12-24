import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * 사건표를 진짜 두 DB에서, 세션마다 다른 연결로, 적힌 순서대로 실행해요.
 *
 *   levels: READ COMMITTED, REPEATABLE READ     이 격리 수준마다 한 번씩 (없으면 DB의 기본값으로 한 번)
 *   setup: schema.sql                           먼저 실행할 파일 (한 줄 SQL도 돼요)
 *   A: BEGIN                                    세션 A가 실행. 격리 수준은 저절로 붙어요
 *   [mysql] A: ...                              MySQL에서만
 *   end: SELECT ...                             모두 끝난 뒤 새 연결로 확인
 *
 * 문장이 0.6초 안에 안 끝나면 누구를 기다리는지 DB에 물어서 적고, 다음 줄로 넘어가요.
 */
public class Sessions {
    static final Map<String, String[]> DBS = new LinkedHashMap<>(Map.of());
    static {
        String host = System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost");
        DBS.put("mysql", new String[]{"MySQL 8.4", "jdbc:mysql://" + host + ":33307/moduta?allowMultiQueries=false&useSSL=false&allowPublicKeyRetrieval=true", "root", "root"});
        DBS.put("postgres", new String[]{"PostgreSQL 17", "jdbc:postgresql://" + host + ":35433/moduta", "moduta", "moduta"});
    }
    static Connection open(String db) throws SQLException {
        String[] d = DBS.get(db);
        return DriverManager.getConnection(d[1], d[2], d[3]);
    }

    /** 세션 하나 = 연결 하나 + 스레드 하나. */
    static class Session {
        final String name; final Connection c; final long id;
        final ExecutorService worker; Future<String> pending; String pendingSql;
        Session(String db, String name) throws SQLException {
            this.name = name; c = open(db);
            worker = Executors.newSingleThreadExecutor(r -> { var t = new Thread(r, "세션 " + name); t.setDaemon(true); return t; });
            try (var s = c.createStatement(); var r = s.executeQuery(db.equals("mysql") ? "SELECT CONNECTION_ID()" : "SELECT pg_backend_pid()")) { r.next(); id = r.getLong(1); }
        }
        void start(String sql) { pendingSql = sql; pending = worker.submit(() -> run(c, sql)); }
        void close() { worker.shutdownNow(); try { c.abort(Runnable::run); } catch (Exception e) { } }
    }

    static String run(Connection c, String sql) {
        try (var s = c.createStatement()) {
            if (!s.execute(sql)) return sql.matches("(?is)(INSERT|UPDATE|DELETE).*") ? s.getUpdateCount() + "행" : "";
            var out = new ArrayList<String>();
            try (var r = s.getResultSet()) {
                int n = r.getMetaData().getColumnCount();
                while (r.next()) { var row = new ArrayList<String>(); for (int i = 1; i <= n; i++) row.add(String.valueOf(r.getObject(i))); out.add(String.join(" ", row)); }
            }
            return out.isEmpty() ? "없음" : String.join(" / ", out).strip().replaceAll(" */? *\\n+ *", " / ");
        } catch (SQLException e) {
            String code = e.getClass().getName().contains("PSQL") || e.getErrorCode() == 0 ? e.getSQLState() : e.getSQLState() + " (" + e.getErrorCode() + ")";
            return "오류 " + code + ": " + e.getMessage().split("\n")[0].replaceAll("^ERROR: ", "");
        }
    }

    /** 지금 잠금을 기다리나? 누구를? */
    static String waitingFor(String db, Session me, Collection<Session> all) throws SQLException {
        String sql = db.equals("mysql")
                ? "SELECT b.trx_mysql_thread_id FROM performance_schema.data_lock_waits w"
                  + " JOIN information_schema.innodb_trx b ON b.trx_id = w.BLOCKING_ENGINE_TRANSACTION_ID"
                  + " JOIN information_schema.innodb_trx r ON r.trx_id = w.REQUESTING_ENGINE_TRANSACTION_ID WHERE r.trx_mysql_thread_id = " + me.id
                : "SELECT unnest(pg_blocking_pids(" + me.id + "))";
        var names = new TreeSet<String>();
        try (var c = open(db); var s = c.createStatement(); var r = s.executeQuery(sql)) {
            while (r.next()) { long id = r.getLong(1); all.stream().filter(x -> x.id == id).forEach(x -> names.add(x.name)); }
        }
        return names.isEmpty() ? "아직 안 끝남" : "기다림: " + String.join(", ", names) + "의 잠금";
    }

    static void playOnce(String db, String level, List<String> lines, Path dir, List<String> log) throws Exception {
        var sessions = new TreeMap<String, Session>();
        var step = Pattern.compile("(?:\\[(\\w+)] )?(\\w+): (.*)");
        log.add("[" + DBS.get(db)[0] + (level.isEmpty() ? "" : " · " + level) + "]");
        try {
            for (String line : lines) {
                var m = step.matcher(line);
                if (!m.matches() || (m.group(1) != null && !m.group(1).equals(db))) continue;
                String who = m.group(2), sql = m.group(3).strip();
                if (who.equals("levels") || who.equals("note")) continue;
                if (who.equals("setup")) { setup(db, sql, dir); continue; }
                if (who.equals("end")) {
                    for (var s : sessions.values()) if (s.pending != null) log.add("  " + s.name + "  (끝까지 안 끝남) " + s.pendingSql);
                    try (var c = open(db)) { log.add("  끝 " + shorten(sql) + "  →  " + run(c, sql)); }
                    continue;
                }
                if (!sessions.containsKey(who)) sessions.put(who, new Session(db, who));
                var me = sessions.get(who);
                if (sql.equals("(기다림)")) { if (me.pending != null) settle(me, 5_000, log); continue; }
                if (me.pending != null) settle(me, 5_000, log);
                if (sql.startsWith("BEGIN") && !level.isEmpty()) {
                    if (db.equals("mysql")) { run(me.c, "SET TRANSACTION ISOLATION LEVEL " + level); } else sql = "BEGIN ISOLATION LEVEL " + level;
                }
                me.start(sql);
                try { String r = me.pending.get(600, TimeUnit.MILLISECONDS); me.pending = null; log.add("  " + who + "  " + shorten(sql) + (r.isEmpty() ? "" : "  →  " + r)); }
                catch (TimeoutException e) { log.add("  " + who + "  " + shorten(sql) + "  →  " + waitingFor(db, me, sessions.values())); }
                for (var s : sessions.values()) if (s != me && s.pending != null) settle(s, 300, log);
            }
        } finally { sessions.values().forEach(Session::close); }
    }
    static void settle(Session s, long ms, List<String> log) throws Exception {
        try { String r = s.pending.get(ms, TimeUnit.MILLISECONDS); s.pending = null; log.add("  " + s.name + "  (기다림이 끝남)" + (r.isEmpty() ? "" : "  →  " + r)); }
        catch (TimeoutException e) { }
    }
    static String shorten(String sql) { return sql.replaceAll("\\s+", " "); }

    static void setup(String db, String what, Path dir) throws Exception {
        String text = what.endsWith(".sql") ? Files.readString(dir.resolve(what)) : what;
        try (var c = open(db); var s = c.createStatement()) {
            for (String one : text.replaceAll("(?m)^--.*$", "").split(";\\s*(\\n|$)")) if (!one.isBlank()) s.execute(one);
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]), out = Path.of(args[1]); Files.createDirectories(out);
        List<Path> files;
        try (var f = Files.list(dir)) { files = f.filter(p -> p.toString().endsWith(".steps") && p.getFileName().toString().startsWith(args.length > 2 ? args[2] : "")).sorted().toList(); }
        for (Path file : files) {
            var lines = Files.readAllLines(file); var log = new ArrayList<String>();
            var levels = lines.stream().filter(l -> l.startsWith("levels: ")).findFirst().map(l -> l.substring(8).split(", *")).orElse(new String[]{""});
            for (String db : DBS.keySet()) for (String level : levels) playOnce(db, level.strip(), lines, dir, log);
            String name = file.getFileName().toString().replace(".steps", "");
            Files.writeString(out.resolve(name + ".txt"), String.join("\n", log) + "\n");
            System.out.println("실행 " + name);
        }
    }
}
