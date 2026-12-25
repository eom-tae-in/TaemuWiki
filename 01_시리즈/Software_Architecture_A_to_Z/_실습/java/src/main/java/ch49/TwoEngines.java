package ch49;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/** 같은 표와 같은 SQL을 H2와 PostgreSQL에 넣고, 답이 같은 것과 다른 것을 봐요. F06의 근거예요. */
public class TwoEngines {
    static final String PAY = "INSERT INTO reward_ledger VALUES('A', 'R1', 200)";
    static String code(Runnable work) { try { work.run(); return "됨"; } catch (Sql e) { return "오류 " + e.state; } }
    static String[] look(Supplier<Connection> open) throws Exception {
        try (var a = open.get(); var b = open.get()) {
            sql(a, "DROP TABLE IF EXISTS reward_ledger", "CREATE TABLE reward_ledger(tenant varchar(9), rental_id varchar(9), points int, PRIMARY KEY(tenant, rental_id))");
            var out = new String[6]; sql(a, PAY); out[0] = code(() -> sql(a, PAY)); out[1] = attempt(() -> one(a, "SELECT count(*) FROM reward_ledger WHERE tenant = 'B'")) + "건";
            a.setAutoCommit(false); code(() -> sql(a, PAY)); out[2] = code(() -> one(a, "SELECT count(*) FROM reward_ledger")); a.rollback();
            sql(b, "DELETE FROM reward_ledger"); b.setAutoCommit(false); sql(a, PAY); long t = System.nanoTime();
            var wait = CompletableFuture.supplyAsync(() -> code(() -> sql(b, PAY)));
            try { wait.get(3, TimeUnit.SECONDS); out[3] = "%.0f초 뒤 %s".formatted((System.nanoTime() - t) / 1e9, wait.join()); } catch (TimeoutException e) { out[3] = "3초 넘게 기다림"; }
            a.commit(); out[4] = wait.isDone() && !out[3].startsWith("3") ? "이미 끝남" : wait.join(); b.rollback();
            out[5] = a.getTransactionIsolation() == Connection.TRANSACTION_READ_COMMITTED ? "READ COMMITTED" : "다른 단계"; a.rollback(); a.setAutoCommit(true); sql(a, "DROP TABLE reward_ledger"); return out;
        }
    }
    public static void main(String[] args) throws Exception {
        var h = look(() -> open("jdbc:h2:mem:engines;DB_CLOSE_DELAY=-1")); var p = look(kit.Kit::pg); int[] w = {40, 20}; row(w, "물음", "H2 2.4.240", "PostgreSQL 17.12");
        String[] q = {"같은 지급을 두 번 넣으면", "B의 지급을 찾으면", "오류가 난 트랜잭션에서 이어서 읽으면", "남이 아직 커밋 안 한 같은 지급을 넣으면", "  남이 커밋하면", "아무것도 안 정했을 때의 격리"};
        for (int i = 0; i < q.length; i++) row(w, q[i], h[i], p[i]); System.exit(0);
    }
}
