package ch17;

import static lab.Lab.*;

import java.sql.*;
import java.util.concurrent.*;

/** 서로 다른 줄을 고쳐서 규칙을 깨는 경우. 대여소에는 한 대가 남아야 하는데 두 직원이 저마다 한 대씩 수리로 빼요. */
public class LastTwo {
    // #region send
    static boolean sendToRepair(Connection c, String bike, CyclicBarrier both)
            throws Exception {
        long left = one(c, "SELECT count(*) FROM station_bike WHERE in_service");
        both.await();                                             // 둘 다 "두 대 남았네"를 봐요
        if (left < 2) return false;                               // 한 대는 남겨야 해요
        write(c, "UPDATE station_bike SET in_service = false WHERE id = ?", bike);
        return true;
    }
    // #endregion
    static void run(String title, int level) throws Exception {
        try (var c = open()) { script(c, "UPDATE station_bike SET in_service = true"); }
        var both = new CyclicBarrier(2); var said = new ConcurrentSkipListMap<String, String>();
        try (var staff = Executors.newFixedThreadPool(2)) {
            for (var bike : new String[]{"B21", "B22"}) staff.submit(() -> {
                try (var c = open()) { c.setTransactionIsolation(level); c.setAutoCommit(false);
                    try { sendToRepair(c, bike, both); c.commit(); said.put(bike, "수리로 보냄"); } catch (SQLException e) { c.rollback(); said.put(bike, "거절 " + e.getSQLState()); }
                } return null; });
        }
        try (var c = open()) { say("%-16s %s, %s → 남은 자전거 %d대", title, "B21 " + said.get("B21").replaceAll("거절.*", "거절(40001)"), "B22 " + said.get("B22").replaceAll("거절.*", "거절(40001)"), (Long) one(c, "SELECT count(*) FROM station_bike WHERE in_service")); }
    }
    public static void main(String[] a) throws Exception {
        try (var c = open()) { script(c, "DROP TABLE IF EXISTS station_bike; CREATE TABLE station_bike(id text PRIMARY KEY, in_service boolean); INSERT INTO station_bike VALUES ('B21', true), ('B22', true)"); }
        run("READ COMMITTED", Connection.TRANSACTION_READ_COMMITTED); run("REPEATABLE READ", Connection.TRANSACTION_REPEATABLE_READ); run("SERIALIZABLE", Connection.TRANSACTION_SERIALIZABLE);
    }
}
