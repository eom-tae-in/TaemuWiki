package ch25;

import static lab.Lab.*;

import java.util.concurrent.*;
import lab.Pg;

/** 원장은 맞는데 잔액이 틀리는 두 방법과, 맞는 방법. 반납 200건을 네 서버가 두 번씩 받아요. */
public class BalanceDrift {
    public static void main(String[] args) throws Exception {
        one("막혔는지 안 보고 늘 더하기", (db, fresh) -> Pg.run(db, "UPDATE balance SET points = points + 200"));
        one("잔액을 읽고, 계산해서, 덮어쓰기", (db, fresh) -> {
            if (!fresh) return;
            int now = Integer.parseInt(Pg.rows(db, "SELECT points FROM balance").get(0));
            Pg.run(db, "UPDATE balance SET points = ?", now + 200);
        });
        one("새로 지급했을 때만 DB에서 더하기", (db, fresh) -> { if (fresh) Pg.run(db, "UPDATE balance SET points = points + 200"); });
    }

    interface Add { void to(java.sql.Connection db, boolean fresh) throws Exception; }
    static void one(String name, Add add) throws Exception {
        try (var pg = new Pg("drift", "rewards"); var pool = Executors.newFixedThreadPool(4)) {
            pg.run("INSERT INTO balance VALUES ('A', 'U1', 0)");
            var jobs = new java.util.ArrayList<Future<?>>();
            for (int copy = 1; copy <= 2; copy++) for (int i = 1; i <= 200; i++) {
                String ride = "R" + i, event = "E" + i + "-" + copy;
                jobs.add(pool.submit(() -> pg.tx(db -> {
                    boolean fresh = Pg.run(db, "INSERT INTO payout VALUES ('A', ?, 'RETURN', 'U1', 200, ?) ON CONFLICT DO NOTHING", ride, event) == 1;
                    add.to(db, fresh);
                    return null;
                })));
            }
            for (var j : jobs) j.get();
            long ledger = pg.number("SELECT sum(points) FROM payout"), balance = pg.number("SELECT points FROM balance");
            say("%s", name); say("  원장 합계 %,d점, 잔액 %,d점 → %s", ledger, balance, ledger == balance ? "같아요" : "%,d점 차이".formatted(balance - ledger));
        }
    }
}
