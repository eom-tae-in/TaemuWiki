package ch45;

import static kit.Kit.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.sql.Connection;
import java.time.Duration;
import kit.Proc;
import remote.RentalSide;

/** 자전거를 확보하고 자물쇠를 열어요. 자물쇠는 따로 켜진 프로그램이에요. */
public class Unlock {
    static HttpResponse<String> ask(int port, String path) throws Exception {
        return RentalSide.HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofMillis(500)).build(), BodyHandlers.ofString());
    }
    public static void tables(Connection db) { sql(db, "DROP SCHEMA IF EXISTS s45 CASCADE", "CREATE SCHEMA s45", "CREATE TABLE s45.rental(id text PRIMARY KEY, bike text, state text, until bigint, held_at timestamptz DEFAULT clock_timestamp())", "CREATE UNIQUE INDEX one_rider ON s45.rental(bike) WHERE state <> 'CANCELLED'"); }
    static String state(Connection db, String id) { return one(db, "SELECT state FROM s45.rental WHERE id = ?", id); }
    static void hold(Connection db, String id) { write(db, "INSERT INTO s45.rental(id, bike, state) VALUES(?, ?, 'HELD')", id, "B-" + id); }

    //#region move
    /** 지금 상태가 맞을 때만 다음으로 넘어가요. */
    static void move(Connection db, String id, String from, String to) {
        write(db, "UPDATE s45.rental SET state = ? WHERE id = ? AND state = ?",
                to, id, from);
    }
    //#endregion

    //#region naive
    static void naive(Connection db, String id, int lock, String how) {
        hold(db, id);
        try {
            var a = ask(lock, "/open?rental=" + id + "&how=" + how);
            move(db, id, "HELD", a.statusCode() == 200 ? "RIDING" : "CANCELLED");
        } catch (Exception noAnswer) {
            move(db, id, "HELD", "CANCELLED");          // 답이 없으니 실패겠지
        }
    }
    //#endregion

    //#region saga
    static void saga(Connection db, String id, int lock, String how) {
        long until = System.currentTimeMillis() + 1000;
        hold(db, id);
        write(db, "UPDATE s45.rental SET state = 'OPENING', until = ?"
                + " WHERE id = ? AND state = 'HELD'", until, id); // 부르기 전에 커밋
        try {
            var a = ask(lock, "/open?rental=" + id + "&how=" + how
                    + "&until=" + until);
            move(db, id, "OPENING",
                    a.statusCode() == 200 ? "RIDING" : "CANCELLED");
        } catch (Exception noAnswer) {
            move(db, id, "OPENING", "UNSURE");          // 모른다고 적어요
        }
    }
    //#endregion

    //#region settle
    /** 확인 중인 대여를 자물쇠에 물어 정해요. 되풀이해서 불러도 돼요. */
    static void settle(Connection db, String id, int lock) throws Exception {
        String truth;
        try { truth = ask(lock, "/state?rental=" + id).body(); }
        catch (IOException stillSilent) { return; }     // 다음에 다시 물어요
        long until = Long.parseLong(one(db,
                "SELECT until FROM s45.rental WHERE id = ?", id));
        if (truth.equals("OPEN")) move(db, id, "UNSURE", "RIDING");
        else if (System.currentTimeMillis() > until + 200)
            move(db, id, "UNSURE", "CANCELLED");        // 이제는 열릴 수 없어요
    }
    //#endregion

    static String ko(String s) { return switch (s) { case "HELD" -> "확보함"; case "OPENING" -> "여는 중"; case "RIDING" -> "타는 중"; case "CANCELLED" -> "취소됨"; case "UNSURE" -> "확인 중"; case "OPEN" -> "열림"; case "LOCKED" -> "잠김"; default -> s; }; }
    static String real(int lock, String id) throws Exception { return ko(ask(lock, "/state?rental=" + id).body()); }

    public static void main(String[] args) throws Exception {
        int[] w = {24, 22, 30};
        try (var db = pg(); var lock = new Proc(LockServer.class)) {
            tables(db); row(w, "자물쇠에 일어난 일", "답 없으면 취소", "확인 중을 두면", "");
            for (var c : new String[][]{{"ok", "열고 답함"}, {"refuse", "배터리가 없어 거절"}, {"lost", "열었는데 답이 사라짐"}, {"slow", "1.2초 뒤에야 움직임"}}) {
                String n = "N-" + c[0], g = "G-" + c[0];
                naive(db, n, lock.port, c[0]); saga(db, g, lock.port, c[0]); String first = state(db, g);
                nap(1500); if (first.equals("UNSURE")) settle(db, g, lock.port);
                String last = state(db, g);
                row(w, c[1], ko(state(db, n)) + ", " + real(lock.port, n), (first.equals(last) ? "" : ko(first) + " → ") + ko(last) + ", " + real(lock.port, g));
            }
            say("\n칸마다 (우리 DB의 상태), (자물쇠의 진짜 상태)예요.");
        }
    }
}
