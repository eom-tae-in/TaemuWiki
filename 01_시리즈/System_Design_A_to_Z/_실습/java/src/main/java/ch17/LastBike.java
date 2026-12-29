package ch17;

import static lab.Lab.*;

import java.sql.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 마지막 한 대 B18을 스무 명이 동시에 눌러요. 다섯 가지 방법으로 막아 봐요. */
public class LastBike {
    interface Way { boolean take(Connection c, int user) throws SQLException; }

    // #region broken
    /** 읽고, 판단하고, 써요. 셋 사이에 틈이 있어요. */
    static boolean readThenWrite(Connection c, int user) throws SQLException {
        var owner = one(c, "SELECT held_by FROM last_bike WHERE id = 'B18'");
        if (owner != null) return false;
        write(c, "UPDATE last_bike SET held_by = ? WHERE id = 'B18'", user);
        return true;
    }
    // #endregion
    // #region conditional
    /** 확인과 변경을 한 문장으로. 바뀐 줄이 1이면 내가 이긴 거예요. */
    static boolean conditional(Connection c, int user) throws SQLException {
        return write(c, """
            UPDATE last_bike SET held_by = ?, version = version + 1
             WHERE id = 'B18' AND held_by IS NULL""", user) == 1;
    }
    // #endregion
    // #region lock
    /** 읽을 때부터 잠가요. 다른 사람은 내 트랜잭션이 끝날 때까지 기다려요. */
    static boolean lockFirst(Connection c, int user) throws SQLException {
        var owner = one(c, "SELECT held_by FROM last_bike WHERE id = 'B18' FOR UPDATE");
        if (owner != null) return false;
        write(c, "UPDATE last_bike SET held_by = ? WHERE id = 'B18'", user);
        return true;
    }
    // #endregion
    // #region version
    /** 잠그지 않고 읽어요. 쓸 때 "내가 본 버전 그대로인가"를 확인해요. */
    static boolean checkVersion(Connection c, int user) throws SQLException {
        var seen = rows(c, "SELECT version, held_by FROM last_bike WHERE id = 'B18'")
            .getFirst().split(" \\| ");
        if (!seen[1].equals("null")) return false;
        return write(c, """
            UPDATE last_bike SET held_by = ?, version = version + 1
             WHERE id = 'B18' AND version = ?""", user, Long.parseLong(seen[0])) == 1;
    }
    // #endregion
    // #region unique
    /** 확보를 줄로 적어요. 끝나지 않은 확보는 자전거마다 한 줄이라는 유일 조건이 막아요. */
    static boolean insertOnly(Connection c, int user) throws SQLException {
        return write(c, """
            INSERT INTO bike_hold(bike_id, user_id) VALUES ('B18', ?)
            ON CONFLICT DO NOTHING""", user) == 1;
    }
    // #endregion

    static void run(String title, int level, Way way) throws Exception {
        try (var c = open()) { script(c, "UPDATE last_bike SET held_by = NULL, version = 7; TRUNCATE bike_hold"); }
        var won = new AtomicInteger(); var lost = new AtomicInteger(); var redo = new AtomicInteger(); var gate = new CyclicBarrier(20);
        try (var people = Executors.newFixedThreadPool(20)) {
            for (int u = 1; u <= 20; u++) { int user = u; people.submit(() -> {
                try (var c = open()) {
                    c.setTransactionIsolation(level); c.setAutoCommit(false); gate.await();
                    while (true) try { boolean ok = way.take(c, user); c.commit(); (ok ? won : lost).incrementAndGet(); break; }
                        catch (SQLException e) { c.rollback(); if (!"40001".equals(e.getSQLState())) throw e; redo.incrementAndGet(); }
                } return null; }); }
        }
        say("%-26s 성공 %2d명   거절 %2d명   다시 시도 %2d번", title, won.get(), lost.get(), redo.get());
    }
    public static void main(String[] a) throws Exception {
        try (var c = open()) { script(c, """
            DROP TABLE IF EXISTS last_bike, bike_hold;
            CREATE TABLE last_bike(id text PRIMARY KEY, held_by int, version bigint NOT NULL); INSERT INTO last_bike VALUES ('B18', NULL, 7);
            CREATE TABLE bike_hold(id bigserial, bike_id text, user_id int, released_at timestamptz);
            CREATE UNIQUE INDEX one_holder ON bike_hold(bike_id) WHERE released_at IS NULL"""); }
        int normal = Connection.TRANSACTION_READ_COMMITTED;
        run("읽고 나서 쓰기", normal, LastBike::readThenWrite);
        run("조건을 붙인 UPDATE", normal, LastBike::conditional);
        run("먼저 잠그기(FOR UPDATE)", normal, LastBike::lockFirst);
        run("버전 확인(낙관적 잠금)", normal, LastBike::checkVersion);
        run("유일 조건에 맡기기", normal, LastBike::insertOnly);
        run("읽고 쓰기 + SERIALIZABLE", Connection.TRANSACTION_SERIALIZABLE, LastBike::readThenWrite);
    }
}
