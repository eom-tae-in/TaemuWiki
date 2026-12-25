package ch34;

import static kit.Kit.*;

/** 표를 묻지 않고 DB가 이미 쓰는 변경 기록(WAL)을 읽어요. ./box up pg는 이 기록을 켜 둬요. */
public class ReadTheLog {
    //#region slot
    static final String OPEN = """
            SELECT pg_create_logical_replication_slot('relay', 'test_decoding')""";
    static final String READ = """
            SELECT data FROM pg_logical_slot_get_changes('relay', NULL, NULL)
            WHERE data LIKE 'table%'""";
    /** 이 자리에서 읽어 갈 때까지 DB가 지우지 못하는 기록의 양. */
    static final String KEPT = """
            SELECT pg_size_pretty(pg_wal_lsn_diff(
                pg_current_wal_lsn(), confirmed_flush_lsn))
            FROM pg_replication_slots WHERE slot_name = 'relay'""";
    //#endregion
    public static void main(String[] args) throws Exception {
        try (var db = pg(); var a = pg(); var b = pg()) {
            sql(db, "DROP TABLE IF EXISTS outbox", "CREATE TABLE outbox(id bigserial PRIMARY KEY, rental_id text)"); one(db, OPEN);
            try {
                a.setAutoCommit(false); b.setAutoCommit(false);
                sql(a, "INSERT INTO outbox(rental_id) VALUES('R1')"); sql(b, "INSERT INTO outbox(rental_id) VALUES('R2')"); b.commit(); a.commit();
                sql(a, "INSERT INTO outbox(rental_id) VALUES('R3')"); a.rollback();
                say("[번호는 R1이 먼저, 커밋은 R2가 먼저, R3은 되돌림]"); rows(db, READ).forEach(r -> say("  " + r.replaceFirst("table public.outbox: ", "").replaceAll("\\[\\w+\\]", "")));
                say(""); say("[읽는 쪽이 멈춘 동안 DB가 못 지우는 기록]"); int[] w = {22, 12};
                row(w, "  읽은 직후", one(db, KEPT));
                sql(db, "INSERT INTO outbox(rental_id) SELECT 'R' || g FROM generate_series(1, 100000) g"); row(w, "  10만 건이 더 쌓임", one(db, KEPT));
                int n = rows(db, READ).size(); row(w, "  다시 읽음", one(db, KEPT), " (" + n + "건을 받음)");
            } finally { one(db, "SELECT pg_drop_replication_slot('relay')"); sql(db, "DROP TABLE outbox"); }
        }
    }
}
