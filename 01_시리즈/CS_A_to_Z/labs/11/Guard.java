import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/** 보호 장치마다 T3와 T7을 지키는지 봐요. "둘 다 읽은 뒤에야 쓰는" 나쁜 순서를 DB에 둔 문(gate)으로 만들어요. */
public class Guard {
    static final String URL = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab");
    static final Object LOCK = new Object();
    static String schema, mode;

    static Connection open() throws SQLException {
        var c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab"));
        try (var s = c.createStatement()) { s.execute("set search_path = " + schema); }
        return c;
    }

    static void setup() throws SQLException {
        try (var c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab")); var s = c.createStatement()) {
            s.execute("drop schema if exists " + schema + " cascade; create schema " + schema + "; set search_path = " + schema
                    + "; create table bike (bike_id text primary key, status text not null); insert into bike values ('B17', 'AVAILABLE')"
                    + "; create table approval (id int generated always as identity primary key, bike_id text not null, user_id text not null)"
                    + "; create table idem (user_id text, key text, approval_id int, primary key (user_id, key)); create table gate (n int); insert into gate values (0)");
            if (mode.contains("유일")) s.execute("create unique index one on approval (bike_id)");
        }
    }

    /** 두 요청이 모두 여기 도착하면 함께 떠나요. 상대가 못 오면 0.4초 뒤에 혼자 가요. */
    static void gate() throws Exception {
        try (var c = open(); var s = c.createStatement()) {
            s.execute("update gate set n = n + 1");
            for (long end = System.nanoTime() + 400_000_000L; System.nanoTime() < end; Thread.sleep(5))
                try (var r = s.executeQuery("select n from gate")) { r.next(); if (r.getInt(1) >= 2) return; }
        }
    }

    // region approve
    static String approve(String user, String key) throws Exception {
        if (mode.contains("JVM")) synchronized (LOCK) { return transaction(user, key); }
        return transaction(user, key);
    }

    static String transaction(String user, String key) throws Exception {
        try (var c = open(); var s = c.createStatement()) {
            c.setAutoCommit(false);
            try {
                if (mode.contains("멱등") && s.executeUpdate("insert into idem values ('" + user + "', '" + key + "') on conflict do nothing") == 0)
                    try (var r = s.executeQuery("select approval_id from idem where user_id = '" + user + "' and key = '" + key + "'")) {
                        r.next(); String again = "201 R" + r.getInt(1); c.commit(); return again;      // 저장된 결과
                    }
                if (mode.contains("조건부")) {
                    gate();
                    if (s.executeUpdate("update bike set status = 'HELD' where bike_id = 'B17' and status = 'AVAILABLE'") == 0) { c.rollback(); return "409"; }
                } else {
                    try (var r = s.executeQuery("select status from bike where bike_id = 'B17'")) { r.next(); if (!r.getString(1).equals("AVAILABLE")) { c.rollback(); return "409"; } }
                    gate();                                                                            // 읽기와 쓰기 사이의 틈
                    s.executeUpdate("update bike set status = 'HELD' where bike_id = 'B17'");
                }
                int id;
                try (var r = s.executeQuery("insert into approval (bike_id, user_id) values ('B17', '" + user + "') returning id")) { r.next(); id = r.getInt(1); }
                if (mode.contains("멱등")) s.executeUpdate("update idem set approval_id = " + id + " where user_id = '" + user + "' and key = '" + key + "'");
                c.commit();
                return "201 R" + id;
            } catch (SQLException e) {
                c.rollback();
                if ("23505".equals(e.getSQLState())) return "409";                                     // 유일 제약 위반
                throw e;
            }
        }
    }
    // endregion

    static int approvals() throws SQLException {
        try (var c = open(); var s = c.createStatement(); var r = s.executeQuery("select count(*) from approval")) { r.next(); return r.getInt(1); }
    }

    /** 인자 세 개면 전체 시험, 다섯 개면 "다른 JVM" 역할로 요청 하나만 보내요. */
    public static void main(String[] args) throws Exception {
        if (args.length == 4) { schema = args[0]; mode = args[1]; System.out.println(approve(args[2], args[3])); return; }
        String[] modes = {"아무것도 없음", "JVM 락", "유일 제약", "조건부 갱신", "멱등 기록만", "조건부 갱신 + 멱등 기록"};
        System.out.println("                          T3: 두 사람이 다툼                        T7: 같은 요청이 겹침");
        System.out.println("보호 장치                 한 JVM              두 JVM               한 JVM              두 JVM");
        int n = 0;
        for (String m : modes) {
            mode = m;
            var line = new StringBuilder(m + " ".repeat(26 - m.chars().map(ch -> ch > 127 ? 2 : 1).sum()));
            for (String[][] who : new String[][][]{{{"U1", "k1"}, {"U2", "k2"}}, {{"U1", "k1"}, {"U1", "k1"}}})
                for (boolean twoJvms : new boolean[]{false, true}) {
                    schema = "guard" + n++;
                    setup();
                    var answers = new ArrayList<String>();
                    if (twoJvms) {
                        var ps = new ArrayList<Process>();
                        for (var w : who) ps.add(new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "Guard", schema, mode, w[0], w[1]).redirectError(ProcessBuilder.Redirect.INHERIT).start());
                        for (var p : ps) answers.add(new String(p.getInputStream().readAllBytes(), "UTF-8").strip());
                    } else try (var pool = Executors.newFixedThreadPool(2)) {
                        var fs = new ArrayList<Future<String>>();
                        for (var w : who) fs.add(pool.submit(() -> approve(w[0], w[1])));
                        for (var f : fs) answers.add(f.get());
                    }
                    Collections.sort(answers);
                    String cell = approvals() + "건 " + answers;
                    line.append(cell).append(" ".repeat(Math.max(1, 20 - cell.length())));
                }
            System.out.println(line);
        }
        try (var c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab")); var s = c.createStatement()) { for (int i = 0; i < n; i++) s.execute("drop schema guard" + i + " cascade"); }
    }
}
