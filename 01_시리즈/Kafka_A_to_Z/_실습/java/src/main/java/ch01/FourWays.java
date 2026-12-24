package ch01;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;

/** 같은 반납 세 건을 동기 호출, DB 작업 테이블, Kafka로 넘겨 보고 응답 시간과 실패의 모양을 견줘요. */
public class FourWays {
    static final List<String> RIDES = List.of("A:R1", "A:R2", "A:R3");

    // 흉내 낸 일. 보상은 30ms, 푸시는 300ms가 걸리고 R2의 푸시는 실패해요
    static void reward(String ride) throws Exception { Thread.sleep(30); }
    static void push(String ride) throws Exception {
        Thread.sleep(300);
        if (ride.equals("A:R2")) throw new IllegalStateException("푸시 서버 오류");
    }

    interface Handler { void returned(String ride) throws Exception; }

    static void measure(String way, Connection db, Handler api) throws Exception {
        say("[%s]", way);
        for (String ride : RIDES) {
            long start = System.nanoTime();
            String answer;
            try { api.returned(ride); answer = "반납 완료"; } catch (IllegalStateException e) { answer = "오류: " + e.getMessage(); }
            say("  %s 응답 %3d ms, 손님이 본 답: %s, DB의 반납: %d건", ride, (System.nanoTime() - start) / 1_000_000, answer,
                    count(db, "SELECT COUNT(*) FROM ride WHERE id='" + ride + "'"));
        }
    }

    public static void main(String[] args) throws Exception {
        // #region direct
        var direct = open();
        measure("응답 전에 모두 처리", direct, ride -> {
            run(direct, "INSERT INTO ride VALUES ('" + ride + "')");      // 반납 확정
            reward(ride);                                                  // 보상까지 기다리고
            push(ride);                                                    // 푸시까지 기다려요
        });
        // #endregion

        // #region jobs
        var jobs = open();
        jobs.setAutoCommit(false);
        measure("DB 작업 테이블", jobs, ride -> {
            run(jobs, "INSERT INTO ride VALUES ('" + ride + "')");
            run(jobs, "INSERT INTO job VALUES ('" + ride + "')");         // 할 일도 같은 트랜잭션에
            jobs.commit();
        });
        // #endregion
        int done = 0;
        for (String ride : RIDES) {                                         // 따로 도는 일꾼: 끝낸 줄은 지워요
            reward(ride); run(jobs, "DELETE FROM job WHERE ride='" + ride + "'"); jobs.commit(); done++;
        }
        say("  일꾼이 끝낸 보상 %d건, 작업 테이블에 남은 줄 %d개", done, count(jobs, "SELECT COUNT(*) FROM job"));

        String topic = topic("four", 1);
        var log = open();
        try (var producer = producer("acks", "all"); var rewards = consumer(group("rewards")); var stats = consumer(group("stats"))) {
            send(producer, topic, 0, "warm", "up");                         // 첫 연결에 드는 시간은 빼고 재요
            // #region log
            measure("Kafka에 적기", log, ride -> {
                run(log, "INSERT INTO ride VALUES ('" + ride + "')");
                send(producer, topic, 0, ride, "반납");                   // 저장됐다는 답까지만 기다려요
            });
            // #endregion
            rewards.subscribe(List.of(topic));
            for (var r : take(rewards, RIDES.size() + 1)) if (!r.key().equals("warm")) reward(r.key());
            rewards.commitSync();
            say("  보상 서비스가 읽은 반납 %d건, 토픽에 남은 레코드 %d개", RIDES.size(), end(topic, 0) - 1);

            say("[나중에 통계 서비스를 새로 붙이면]");
            say("  작업 테이블에서 볼 수 있는 지난 반납 %d건", count(jobs, "SELECT COUNT(*) FROM job"));
            stats.subscribe(List.of(topic));
            say("  Kafka에서 볼 수 있는 지난 반납 %d건", take(stats, RIDES.size() + 1).size() - 1);
        }
    }

    static Connection open() throws SQLException {
        var db = DriverManager.getConnection("jdbc:sqlite::memory:");
        run(db, "CREATE TABLE ride(id TEXT PRIMARY KEY)"); run(db, "CREATE TABLE job(ride TEXT PRIMARY KEY)");
        return db;
    }
    static void run(Connection db, String sql) throws SQLException { try (var s = db.createStatement()) { s.executeUpdate(sql); } }
    static int count(Connection db, String sql) throws SQLException {
        try (var s = db.createStatement(); var rs = s.executeQuery(sql)) { rs.next(); return rs.getInt(1); }
    }
}
