package ch30;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;

/** 같은 반납을 가리키는 사건 둘(E1, E2)을 소비자 둘이 똑같은 순간에 처리해요. 200판. */
public class AtOnce {
    interface Pay { void go(Connection c, int ride) throws Exception; }
    // #region look
    static void lookThenPay(Connection c, int ride) throws Exception {
        if (!rows(c, "SELECT 1 FROM paid_loose WHERE ride = ?", ride).isEmpty()) return;
        write(c, "INSERT INTO paid_loose VALUES (?, 200)", ride);    // 둘 다 여기까지 와요
        write(c, "UPDATE wallet SET points = points + 200 WHERE id = 1");
    }
    // #endregion
    // #region unique
    static void insertDecides(Connection c, int ride) throws Exception {
        int mine = write(c, """
            INSERT INTO paid(ride, points) VALUES (?, 200)
            ON CONFLICT (ride) DO NOTHING""", ride);
        if (mine == 1) write(c, "UPDATE wallet SET points = points + 200 WHERE id = 1");
    }
    // #endregion
    static void run(String name, String table, Pay pay) throws Exception {
        try (var c = open(); var pool = pool(2); var two = Executors.newFixedThreadPool(2)) {
            script(c, "DROP TABLE IF EXISTS paid, paid_loose, wallet; CREATE TABLE paid(ride int PRIMARY KEY, points int); CREATE TABLE paid_loose(ride int, points int); CREATE TABLE wallet(id int PRIMARY KEY, points int); INSERT INTO wallet VALUES (1, 0)");
            for (int i = 1; i <= 200; i++) { int ride = i; var gate = new CyclicBarrier(2); var both = new ArrayList<Future<?>>();
                for (int k = 0; k < 2; k++) both.add(two.submit(() -> { try (var x = pool.getConnection()) { x.setAutoCommit(false); gate.await(); pay.go(x, ride); x.commit(); } return null; }));
                for (var f : both) f.get(); }
            say("%-18s 지급 %3s건, 나간 점수 %,6d점 (맞는 값 40,000점)", name, one(c, "SELECT count(*) FROM " + table), (int) one(c, "SELECT points FROM wallet"));
        }
    }
    public static void main(String[] a) throws Exception { run("먼저 찾아보고 지급", "paid_loose", AtOnce::lookThenPay); run("넣은 쪽만 지급", "paid", AtOnce::insertDecides); }
}
