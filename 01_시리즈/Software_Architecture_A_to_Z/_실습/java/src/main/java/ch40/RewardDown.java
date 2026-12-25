package ch40;

import static kit.Kit.*;

import java.util.concurrent.CompletableFuture;
import kit.Proc;
import kit.Ride;
import remote.RentalSide;
import remote.RewardServer;

/** 보상 서비스만 죽였다가 다시 켜요. 반납은 1초에 20건쯤 계속 와요. PostgreSQL과 진짜 프로세스. */
public class RewardDown {
    static volatile boolean closing = true, running = true; static volatile int port, closed, failed;

    public static void main(String[] args) throws Exception {
        try (var db = pg()) { RentalSide.tables(db); RewardServer.tables(db); }
        var first = new Proc(RewardServer.class, 0, 10); port = first.port;
        var returns = CompletableFuture.runAsync(() -> { try (var db = pg()) { for (int i = 1; closing; i++) { try { RentalSide.close(db, "A", "R" + i, "E" + i, "U1", Ride.BEFORE); closed++; } catch (Exception e) { failed++; } nap(49); } } catch (Exception e) { failed++; } });
        var relay = CompletableFuture.runAsync(() -> { try (var db = pg()) { db.setAutoCommit(false); while (running) try { if (RentalSide.deliverOne(db, port) == null) nap(20); } catch (Exception down) { nap(100); } } catch (Exception e) { } });
        int[] w = {7, 23, 8, 8, 8}; row(w, "때", "일어난 일", "반납", "미확인", "지급", "가장 오래된 미확인");
        Proc second = null; long t0 = System.nanoTime();
        try (var look = pg()) {
            for (int s = 1; s <= 10; s++) {
                String what = "";
                nap(1000 * s - (System.nanoTime() - t0) / 1_000_000);
                if (s == 2) { what = "보상 서비스를 죽임"; } if (s == 5) { what = "보상 서비스를 다시 켬"; } if (s == 9) { what = "반납이 그침"; }
                String age = one(look, "SELECT coalesce(round(extract(epoch from clock_timestamp() - min(created_at)))::text, '없음') FROM rides.outbox WHERE NOT delivered");
                int wait = RentalSide.waiting(look);
                row(w, s + "초", what, closed + "건", wait + "건", one(look, "SELECT count(*) FROM benefits.ledger") + "건", age.equals("없음") ? age : wait < 5 ? "1초 안" : age + "초");
                if (s == 2) first.kill(); if (s == 5) { second = new Proc(RewardServer.class, 0, 10); port = second.port; } if (s == 9) closing = false;
            }
            running = false; returns.join(); relay.join();
            say(""); say("반납 실패 %d건, 반납 %s건, 지급 %s건", failed, one(look, "SELECT count(*) FROM rides.rental"), one(look, "SELECT count(*) FROM benefits.ledger"));
            sql(look, "DROP SCHEMA rides CASCADE", "DROP SCHEMA benefits CASCADE");
        } finally { first.kill(); if (second != null) second.kill(); }
    }
}
