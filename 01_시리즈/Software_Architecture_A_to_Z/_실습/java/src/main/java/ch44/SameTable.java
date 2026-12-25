package ch44;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.concurrent.CompletableFuture;

/** 지역의 상태와 대여가 같은 DB에 있어도, 승인과 정지가 겹치면 어떻게 되는지 PostgreSQL에서 봐요. */
public class SameTable {
    static final int[] W = {26, 14, 18};
    static void approve(Connection db, String lock) throws Exception {
        //#region approve
        // lock은 "" 또는 "FOR SHARE"
        write(db, "INSERT INTO s44.rental SELECT 'R1' FROM s44.region"
                + " WHERE id = 'A' AND open " + lock);
        //#endregion
    }
    static void run(String name, String lock, boolean stopFirst) throws Exception {
        try (var a = pg(); var b = pg(); var see = pg()) {
            sql(see, "TRUNCATE s44.rental", "UPDATE s44.region SET open = true"); a.setAutoCommit(false); b.setAutoCommit(false);
            if (stopFirst) {
                write(b, "UPDATE s44.region SET open = false WHERE id = 'A'");
                var late = CompletableFuture.runAsync(() -> { try { approve(a, lock); a.commit(); } catch (Exception e) { throw new IllegalStateException(e); } });
                nap(300); boolean waits = !late.isDone(); b.commit(); late.join();
                row(W, name, waits ? "승인" : "없음", one(see, "SELECT count(*) FROM s44.rental") + "건", "정지가 먼저 시작"); return;
            }
            approve(a, lock);                                              // 승인이 아직 커밋 전
            long t = System.nanoTime();
            var stop = CompletableFuture.supplyAsync(() -> { try { write(b, "UPDATE s44.region SET open = false WHERE id = 'A'"); b.commit(); return (System.nanoTime() - t) / 1_000_000; } catch (Exception e) { throw new IllegalStateException(e); } });
            nap(300); boolean shown = stop.isDone(); a.commit(); long waited = stop.join();
            row(W, name, waited < 100 ? "없음" : "정지", (shown ? one(see, "SELECT count(*) FROM s44.rental") : "0") + "건", "승인이 먼저 시작");
        }
    }
    public static void main(String[] args) throws Exception {
        try (var db = pg()) { sql(db, "DROP SCHEMA IF EXISTS s44 CASCADE", "CREATE SCHEMA s44", "CREATE TABLE s44.region(id text PRIMARY KEY, open boolean)", "INSERT INTO s44.region VALUES('A', true)", "CREATE TABLE s44.rental(id text)"); }
        row(W, "승인하는 문장", "기다린 쪽", "\"멈춤\" 뒤 저장", "겹친 모양");
        run("그냥 읽고 저장", "", false); run("FOR SHARE로 읽고 저장", "FOR SHARE", false); run("FOR SHARE로 읽고 저장", "FOR SHARE", true);
        try (var db = pg()) { sql(db, "DROP SCHEMA s44 CASCADE"); }
    }
}
