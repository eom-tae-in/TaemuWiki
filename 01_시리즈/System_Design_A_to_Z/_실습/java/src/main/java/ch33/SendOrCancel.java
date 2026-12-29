package ch33;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;

/** "취소"와 "발송"이 똑같은 순간에 같은 명령을 집어요. 300판. */
public class SendOrCancel {
    interface Move { boolean go(Connection c, int id) throws Exception; }
    static boolean waiting(Connection c, int id) throws Exception { return "PENDING".equals(one(c, "SELECT status FROM cmd WHERE id = ?", id)); }

    // #region look
    static boolean sendLook(Connection c, int id) throws Exception {
        if (!waiting(c, id)) return false;           // 읽고
        write(c, "UPDATE cmd SET status = 'SENT' WHERE id = ?", id);    // 적어요
        return true;                                 // 자물쇠로 보내요
    }
    static boolean cancelLook(Connection c, int id) throws Exception {
        if (!waiting(c, id)) return false;
        write(c, "UPDATE cmd SET status = 'CANCELLED' WHERE id = ?", id);
        return true;                                 // 자전거를 풀어요
    }
    // #endregion
    // #region one
    static final String TAKE = """
        UPDATE cmd SET status = ? WHERE id = ? AND status = 'PENDING'""";
    static boolean sendOne(Connection c, int id) throws Exception {
        return write(c, TAKE, "SENDING", id) == 1;   // 이긴 쪽만 보내요
    }
    static boolean cancelOne(Connection c, int id) throws Exception {
        return write(c, TAKE, "CANCELLED", id) == 1; // 이긴 쪽만 자전거를 풀어요
    }
    // #endregion
    static void run(String name, Move send, Move cancel) throws Exception {
        try (var c = open(); var pool = pool(2); var two = Executors.newFixedThreadPool(2)) {
            script(c, "DROP TABLE IF EXISTS cmd; CREATE TABLE cmd(id int PRIMARY KEY, status text); INSERT INTO cmd SELECT g, 'PENDING' FROM generate_series(1, 300) g");
            int both = 0, sent = 0, cancelled = 0;
            for (int i = 1; i <= 300; i++) { int id = i; var gate = new CyclicBarrier(2);
                Future<Boolean> s = two.submit(() -> { try (var x = pool.getConnection()) { gate.await(); return send.go(x, id); } }), k = two.submit(() -> { try (var x = pool.getConnection()) { gate.await(); return cancel.go(x, id); } });
                if (s.get() && k.get()) both++; else if (s.get()) sent++; else cancelled++; }
            check(both + sent + cancelled == 300, "합");
            say("%s보냈는데 자전거도 풀림 %3d판   한쪽만 이긴 판 %3d", pad(name, 18), both, sent + cancelled);
        }
    }
    public static void main(String[] a) throws Exception {
        run("읽고 나서 적기", SendOrCancel::sendLook, SendOrCancel::cancelLook); run("조건을 건 UPDATE", SendOrCancel::sendOne, SendOrCancel::cancelOne);
    }
}
