import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/**
 * 승인 커밋과 이벤트 발행 사이에서 프로세스를 진짜로 죽여 봐요(Runtime.halt).
 * 브로커는 한 줄씩 덧붙이는 파일로 흉내 내요. DB와 브로커가 서로 다른 시스템이라는 점만 진짜와 같아요.
 */
public class Outbox {
    static final String URL = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab");

    static Connection open() throws SQLException {
        Connection c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab"));
        c.setSchema("outbox13");
        return c;
    }

    static void sql(Connection c, String... all) throws SQLException {
        try (Statement s = c.createStatement()) { for (String q : all) s.execute(q); }
    }

    static int count(Connection c, String q) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(q)) { r.next(); return r.getInt(1); }
    }

    static void publish(Path broker, String event) throws IOException {
        Files.writeString(broker, event + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    // region direct
    /** 커밋하고 나서 바로 발행 */
    static void commitThenPublish(Connection c, Path broker, String crash) throws Exception {
        sql(c, "insert into approval values ('R1', 'B17')");
        c.commit();
        if (crash.equals("커밋 직후")) Runtime.getRuntime().halt(1);
        publish(broker, "e-R1 BikeHeld B17");
    }

    /** 발행하고 나서 커밋 */
    static void publishThenCommit(Connection c, Path broker, String crash) throws Exception {
        sql(c, "insert into approval values ('R1', 'B17')");
        publish(broker, "e-R1 BikeHeld B17");
        if (crash.equals("발행 직후")) Runtime.getRuntime().halt(1);
        c.commit();
    }
    // endregion

    // region outbox
    /** 아웃박스: 승인과 "보낼 것"을 한 트랜잭션에 적기 */
    static void withOutbox(Connection c, String crash) throws Exception {
        sql(c, "insert into approval values ('R1', 'B17')",
               "insert into outbox values ('e-R1', 'BikeHeld B17', null)");
        c.commit();
        if (crash.equals("커밋 직후")) Runtime.getRuntime().halt(1);
    }

    /** 따로 도는 발행기: 아직 안 보낸 것을 보내고 표시해요 */
    static void relay(Connection c, Path broker, String crash) throws Exception {
        List<String> ids = new ArrayList<>();
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
                "select event_id, body from outbox where published_at is null order by event_id for update skip locked")) {
            while (r.next()) { publish(broker, r.getString(1) + " " + r.getString(2)); ids.add(r.getString(1)); }
        }
        if (crash.equals("발행 직후")) Runtime.getRuntime().halt(1);          // 보냈는데 표시를 못 했어요
        for (String id : ids) sql(c, "update outbox set published_at = now() where event_id = '" + id + "'");
        c.commit();
    }
    // endregion

    // region inbox
    /** 받는 쪽: 처리한 번호를 업무 변경과 같은 트랜잭션에 적어요 */
    static void consume(Connection c, String eventId, boolean remember) throws SQLException {
        if (remember) try (PreparedStatement p = c.prepareStatement("insert into inbox values (?) on conflict do nothing")) {
            p.setString(1, eventId);
            if (p.executeUpdate() == 0) { c.commit(); return; }              // 이미 한 일이에요
        }
        sql(c, "update stats set held_count = held_count + 1");
        c.commit();
    }
    // endregion

    static void child(String step, Path broker, String crash) throws Exception {   // 다른 프로세스로 실행하고 끝을 기다려요
        new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(), "-cp", System.getProperty("java.class.path"),
            "Outbox", step, broker.toString(), crash).inheritIO().start().waitFor();
    }

    static void report(String name, Path broker, boolean remember) throws Exception {
        List<String> events = Files.exists(broker) ? Files.readAllLines(broker) : List.of();
        try (Connection c = open()) {
            c.setAutoCommit(false);
            for (String e : events) consume(c, e.split(" ")[0], remember);
            System.out.printf("%-34s 승인 %d건, 브로커에 도착 %d번, 통계 %d%n", name,
                count(c, "select count(*) from approval"), events.size(), count(c, "select held_count from stats"));
            sql(c, "truncate approval, outbox, inbox", "update stats set held_count = 0");
            c.commit();
        }
        Files.deleteIfExists(broker);
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 3) {
            try (Connection c = open()) {
                c.setAutoCommit(false);
                Path broker = Path.of(args[1]);
                switch (args[0]) {
                    case "1" -> commitThenPublish(c, broker, args[2]);
                    case "2" -> publishThenCommit(c, broker, args[2]);
                    case "3" -> withOutbox(c, args[2]);
                    default -> relay(c, broker, args[2]);
                }
            }
            return;
        }
        try (Connection c = open()) {
            sql(c, "drop schema if exists outbox13 cascade", "create schema outbox13", "set search_path = outbox13",
                "create table approval (approval_id text primary key, bike_id text)",
                "create table outbox (event_id text primary key, body text, published_at timestamptz)",
                "create table inbox (event_id text primary key)", "create table stats (held_count int)", "insert into stats values (0)");
        }
        Path b = Files.createTempDirectory("broker").resolve("events.log");
        System.out.println("[커밋한 뒤 발행]");
        child("1", b, "없음");       report("  아무 일 없음", b, false);
        child("1", b, "커밋 직후");  report("  커밋 직후 죽음", b, false);
        System.out.println("[발행한 뒤 커밋]");
        child("2", b, "발행 직후");  report("  발행 직후 죽음", b, false);
        System.out.println("[아웃박스 + 발행기]");
        child("3", b, "커밋 직후"); child("발행기", b, "없음"); report("  커밋 직후 죽고, 발행기가 나중에 보냄", b, false);
        child("3", b, "없음"); child("발행기", b, "발행 직후"); child("발행기", b, "없음"); report("  발행 뒤 표시 못 하고 죽음", b, false);
        child("3", b, "없음"); child("발행기", b, "발행 직후"); child("발행기", b, "없음"); report("  같은 상황 + 받는 쪽이 번호를 기억", b, true);
        try (Connection c = open()) { sql(c, "drop schema outbox13 cascade"); }
    }
}
