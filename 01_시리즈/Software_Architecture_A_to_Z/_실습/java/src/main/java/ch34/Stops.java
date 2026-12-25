package ch34;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.List;

/** 반납부터 확인까지 네 군데에서 프로세스를 진짜로 죽이고, 다시 켜서 끝까지 가요. PostgreSQL. */
public class Stops {
    static int at; static void here(int point) { if (at == point) Runtime.getRuntime().halt(137); }

    //#region flow
    /** 대여의 커밋 하나. 반납과 보낼 일이 함께 남아요. */
    static void close(Connection rental) throws Exception {
        rental.setAutoCommit(false);
        sql(rental, "UPDATE rental SET closed = true WHERE id = 'R1'",
                "INSERT INTO outbox VALUES ('E1', 'R1', false)");
        here(1); rental.commit(); here(2);
    }
    /** 보상의 커밋 하나와 대여의 확인 하나. 둘은 따로예요. */
    static void relay(Connection rental, Connection rewards) throws Exception {
        rewards.setAutoCommit(false);
        for (String id : rows(rental, "SELECT id FROM outbox WHERE NOT sent")) {
            deliver(rewards, id); rewards.commit(); here(3);
            write(rental, "UPDATE outbox SET sent = true WHERE id = ?", id);
            rental.commit(); here(4);
        }
    }
    //#endregion
    static void deliver(Connection rewards, String id) {
        sql(rewards, "UPDATE arrivals SET n = n + 1");
        int first = write(rewards, "INSERT INTO inbox VALUES (?) ON CONFLICT DO NOTHING", id);
        if (first == 1) sql(rewards, "INSERT INTO ledger VALUES ('R1', 200)");
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { at = Integer.parseInt(args[0]); try (var a = pg(); var b = pg()) { if (one(a, "SELECT closed FROM rental").equals("f")) close(a); else a.setAutoCommit(false); relay(a, b); } return; }
        String[] names = {"", "반납 커밋 전", "반납 커밋 뒤, 보내기 전", "보상 커밋 뒤, 확인 전", "확인 커밋 뒤"};
        int[] w = {25, 28, 24, 5}; row(w, "죽은 곳", "죽은 직후", "다시 켠 뒤", "도착");
        for (int point = 1; point <= 4; point++) try (var db = pg()) {
            sql(db, "DROP TABLE IF EXISTS rental, outbox, inbox, ledger, arrivals", "CREATE TABLE rental(id text, closed boolean)", "INSERT INTO rental VALUES('R1', false)", "CREATE TABLE outbox(id text PRIMARY KEY, rental_id text, sent boolean)", "CREATE TABLE inbox(id text PRIMARY KEY)", "CREATE TABLE ledger(rental_id text PRIMARY KEY, points int)", "CREATE TABLE arrivals(n int)", "INSERT INTO arrivals VALUES(0)");
            run(point); String dead = look(db); run(0);
            row(w, names[point], dead, look(db), one(db, "SELECT n FROM arrivals") + "번");
            sql(db, "DROP TABLE rental, outbox, inbox, ledger, arrivals");
        }
    }
    static String look(Connection db) { String o = one(db, "SELECT sent FROM outbox"); return (one(db, "SELECT closed FROM rental").equals("t") ? "반납됨" : "타는 중") + ", " + (one(db, "SELECT count(*) FROM ledger").equals("1") ? "200점" : "0점") + ", " + (o == null ? "보낼 일 없음" : o.equals("t") ? "확인됨" : "미확인"); }
    static void run(int point) throws Exception { new ProcessBuilder(List.of(System.getProperty("java.home") + "/bin/java", "-cp", System.getProperty("java.class.path"), "ch34.Stops", "" + point)).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor(); }
}
