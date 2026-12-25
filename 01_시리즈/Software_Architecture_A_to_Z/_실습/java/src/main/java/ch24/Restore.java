package ch24;

import static kit.Kit.*;

import java.nio.file.*;
import java.sql.Connection;

/** 백업으로 되살렸을 때 두 업무의 기록이 서로 맞는지. H2의 진짜 백업(SCRIPT)과 복구(RUNSCRIPT)를 써요. */
public class Restore {
    static final String RENTAL = "CREATE TABLE rental(id VARCHAR(9) PRIMARY KEY, closed BOOLEAN)", LEDGER = "CREATE TABLE ledger(rental_id VARCHAR(9) PRIMARY KEY, points INT)";

    public static void main(String[] args) throws Exception {
        var dir = Files.createTempDirectory("restore"); int[] w = {20, 24, 24};
        row(w, "", "DB 하나", "DB 둘");
        try (var both = h2("both"); var rental = h2("rental24"); var rewards = h2("rewards24")) {
            sql(both, RENTAL, LEDGER); sql(rental, RENTAL); sql(rewards, LEDGER);
            for (var id : new String[]{"R1", "R2"}) { write(both, "INSERT INTO rental VALUES(?, FALSE)", id); write(rental, "INSERT INTO rental VALUES(?, FALSE)", id); }
            close(both, both, "R1"); close(rental, rewards, "R1");
            backup(both, dir, "both"); backup(rental, dir, "rental");                  // 10:00
            close(both, both, "R2"); close(rental, rewards, "R2");                      // 10:05
            row(w, "10:05 사고 직전", look(both, both), look(rental, rewards));
            // 대여 표가 든 디스크가 망가져 10시 백업으로 되살려요. 보상 DB는 멀쩡해요
            try (var b2 = restore(dir, "both"); var r2 = restore(dir, "rental")) {
                row(w, "10:00 백업으로 복구", look(b2, b2), look(r2, rewards));
                row(w, "서로 안 맞는 대여", mismatch(b2, b2), mismatch(r2, rewards));
            }
        }
    }
    static void close(Connection rental, Connection rewards, String id) { write(rental, "UPDATE rental SET closed = TRUE WHERE id = ?", id); write(rewards, "INSERT INTO ledger VALUES(?, 200)", id); }
    static void backup(Connection c, Path dir, String name) { rows(c, "SCRIPT TO '" + dir.resolve(name + ".sql") + "'"); }
    static Connection restore(Path dir, String name) { var c = h2(name + "-restored"); sql(c, "RUNSCRIPT FROM '" + dir.resolve(name + ".sql") + "'"); return c; }
    static String look(Connection rental, Connection rewards) { return "반납 " + one(rental, "SELECT COUNT(*) FROM rental WHERE closed") + "건, 지급 " + one(rewards, "SELECT COUNT(*) FROM ledger") + "건"; }
    //#region reconcile
    /** 지급은 있는데 대여는 아직 타는 중인 것을 찾아요. */
    static String mismatch(Connection rental, Connection rewards) {
        var paid = rows(rewards, "SELECT rental_id FROM ledger ORDER BY 1");
        var closed = rows(rental, "SELECT id FROM rental WHERE closed");
        var wrong = paid.stream().filter(id -> !closed.contains(id)).toList();
        return wrong.isEmpty() ? "없음" : wrong.size() + "건 " + wrong;
    }
    //#endregion
}
