package ch29;

import static lab.Lab.*;

/** DB가 스스로 적는 변경 기록(WAL)을 읽어요. 먼저 PG_OPTS="-c wal_level=logical" ./box up pg */
public class ReadTheLog {
    public static void main(String[] a) throws Exception {
        try (var c = open(); var slow = open()) {
            script(c, "DROP TABLE IF EXISTS letters; CREATE TABLE letters(seq bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, ride text)");
            rows(c, "SELECT pg_drop_replication_slot(slot_name) FROM pg_replication_slots"); rows(c, "SELECT pg_create_logical_replication_slot('relay', 'test_decoding')");
            slow.setAutoCommit(false); write(slow, "INSERT INTO letters(ride) VALUES ('R1')"); write(c, "INSERT INTO letters(ride) VALUES ('R2')"); slow.commit();
            slow.setAutoCommit(true); slow.setAutoCommit(false); write(slow, "INSERT INTO letters(ride) VALUES ('R9')"); slow.rollback();
            // #region slot
            String read = "SELECT data FROM pg_logical_slot_peek_changes('relay', NULL, NULL)";
            for (var line : rows(c, read)) if (line.startsWith("table")) say("  %s", line);
            // #endregion
            slow.setAutoCommit(true);
            String kept = "SELECT pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)) FROM pg_replication_slots";
            say("읽지 않은 채 쌓인 변경 기록 %s", (Object) one(c, kept));
            write(c, "INSERT INTO letters(ride) SELECT repeat('x', 200) FROM generate_series(1, 200000)");
            say("20만 줄을 더 저장한 뒤      %s", (Object) one(c, kept));
            rows(c, "SELECT count(*) FROM pg_logical_slot_get_changes('relay', NULL, NULL)"); script(c, "CHECKPOINT"); write(c, "INSERT INTO letters(ride) VALUES ('R3')"); rows(c, "SELECT count(*) FROM pg_logical_slot_get_changes('relay', NULL, NULL)");
            say("끝까지 읽은 뒤             %s", (Object) one(c, kept)); rows(c, "SELECT pg_drop_replication_slot('relay')");
        }
    }
}
