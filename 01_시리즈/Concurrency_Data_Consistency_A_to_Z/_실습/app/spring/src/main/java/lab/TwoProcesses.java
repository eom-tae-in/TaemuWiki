package lab;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/** 커밋까지 감싼 클래스 자물쇠가, 프로세스가 둘일 때도 지켜 주는지 봐요. 스프링 없이 JDBC만 써요. */
public class TwoProcesses {
    static final int EACH = 300;
    static Connection open(String db) throws SQLException {
        String host = System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost");
        return db.equals("mysql") ? DriverManager.getConnection("jdbc:mysql://" + host + ":33307/moduta?useSSL=false&allowPublicKeyRetrieval=true", "root", "root")
                : DriverManager.getConnection("jdbc:postgresql://" + host + ":35433/moduta", "moduta", "moduta");
    }
    // #region locked
    static void addOne(Connection c) throws SQLException {
        synchronized (TwoProcesses.class) {          // 이 JVM 안에 하나뿐인 자물쇠
            int seen;
            try (var s = c.createStatement(); var r = s.executeQuery(
                    "SELECT bikes FROM dock WHERE id = 1")) {
                r.next(); seen = r.getInt(1);
            }
            try (var p = c.prepareStatement(
                    "UPDATE dock SET bikes = ? WHERE id = 1")) {
                p.setInt(1, seen + 1); p.executeUpdate();
            }
            c.commit();                              // 커밋까지 감쌌어요
        }
    }
    // #endregion

    /** args: DB 이름, 스레드 수. "준비"를 적고, 표준 입력으로 출발 신호를 받으면 시작해요. */
    static void work(String db, int threads) throws Exception {
        try (var pool = Executors.newFixedThreadPool(threads)) {
            var ready = new CountDownLatch(threads); var go = new CountDownLatch(1); var all = new ArrayList<Future<?>>();
            for (int i = 0; i < threads; i++) all.add(pool.submit(() -> {
                try (var c = open(db)) { c.setAutoCommit(false); ready.countDown(); go.await(); for (int k = 0; k < EACH; k++) addOne(c); return null; }
            }));
            ready.await(); System.out.println("준비"); System.in.read(); go.countDown();
            for (var f : all) f.get(60, TimeUnit.SECONDS);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2) { work(args[0], Integer.parseInt(args[1])); return; }
        for (String db : Lab.DBS.keySet()) {
            System.out.println("[" + Lab.DBS.get(db) + "]");
            for (int processes : new int[]{1, 2}) {
                try (var c = open(db); var s = c.createStatement()) {
                    s.execute("DROP TABLE IF EXISTS dock"); s.execute("CREATE TABLE dock (id INTEGER PRIMARY KEY, bikes INTEGER NOT NULL)"); s.execute("INSERT INTO dock VALUES (1, 0)");
                }
                var running = new ArrayList<Process>();
                try {
                    for (int i = 0; i < processes; i++) {
                        var b = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-cp", System.getProperty("java.class.path"), "lab.TwoProcesses", db, "" + 2 / processes);
                        b.redirectError(ProcessBuilder.Redirect.INHERIT); running.add(b.start());
                    }
                    for (var p : running) while (p.getInputStream().read() != '\n') { }                      // 모두 준비될 때까지
                    for (var p : running) { p.getOutputStream().write('\n'); p.getOutputStream().flush(); }      // 함께 출발
                    for (var p : running) if (!p.waitFor(90, TimeUnit.SECONDS) || p.exitValue() != 0) throw new IllegalStateException("작업 프로세스 실패");
                } finally { running.forEach(Process::destroy); }
                try (var c = open(db); var r = c.createStatement().executeQuery("SELECT bikes FROM dock")) {
                    r.next(); int got = r.getInt(1);
                    Lab.say("프로세스 %d개 × 스레드 %d개, 모두 %d번 더함: %d", processes, 2 / processes, 2 * EACH, got);
                    Lab.must((got == 2 * EACH) == (processes == 1), "프로세스 " + processes);
                }
            }
        }
    }
}
