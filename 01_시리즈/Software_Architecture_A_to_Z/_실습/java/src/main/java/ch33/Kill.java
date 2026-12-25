package ch33;

import static kit.Kit.*;

import java.io.File;
import java.util.Map;

/** 반납이 커밋된 바로 뒤에 프로세스를 진짜로 죽이고, 다시 켜서 200점이 살아나는지 봐요. PostgreSQL. */
public class Kill {
    static int start(String... args) throws Exception {
        var cmd = new java.util.ArrayList<>(java.util.List.of(System.getProperty("java.home") + "/bin/java", "-cp", System.getProperty("java.class.path"), "ch33.Child")); cmd.addAll(java.util.List.of(args));
        return new ProcessBuilder(cmd).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start().waitFor();
    }
    static String paid(java.sql.Connection db) { return one(db, "SELECT count(*) FROM ledger").equals("0") ? "없음" : "200점"; }

    public static void main(String[] args) throws Exception {
        var names = Map.of("plain", "커밋 뒤 리스너", "logged", "Modulith 발행 기록", "outbox", "보낼 일(outbox)");
        int[] w = {20, 11, 26, 13, 13}; row(w, "방법", "종료 번호", "죽은 직후에 남은 것", "그냥 다시 켬", "다시 보내기 켬");
        try (var db = pg()) {
            for (String m : Child.MODES) {
                sql(db, "DROP TABLE IF EXISTS rental, ledger, todo, event_publication", "CREATE TABLE rental(id text PRIMARY KEY)", "CREATE TABLE ledger(id text, points int)", "CREATE TABLE todo(id text PRIMARY KEY, sent boolean)");
                int exit = start(m, "close", "false");
                String note = m.equals("plain") ? "없음" : m.equals("logged") ? "기록 " + one(db, "SELECT status FROM event_publication WHERE completion_date IS NULL") : "보낼 일 " + one(db, "SELECT count(*) FROM todo WHERE NOT sent") + "건";
                String left = "반납 " + one(db, "SELECT count(*) FROM rental") + ", " + note;
                start(m, "restart", "false"); String plain = paid(db);
                start(m, "restart", "true"); String again = paid(db);
                row(w, names.get(m), exit, left, plain, again);
            }
            sql(db, "DROP TABLE IF EXISTS rental, ledger, todo, event_publication");
        }
    }
}
