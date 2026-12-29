package ch18;

import static lab.Lab.*;

/** 대여 100만 건에서 "내 최근 대여 20건"(보통 이용자 50건, 법인 계정 5만 건)과 "지역 A의 최근 대여, 5,000번째 페이지"를 찾아요. */
public class FindRides {
    static void show(String what, Plan p) { say("%-34s %,7d쪽  %8.2fms", what, p.pages(), p.ms()); }
    // #region query
    static final String MINE = """
        SELECT id, created_at FROM big_rides
         WHERE tenant_id = 'A' AND user_id = %d
         ORDER BY created_at DESC, id DESC LIMIT 20""";
    // #endregion
    static void two(java.sql.Connection c, String index) throws Exception {
        var few = plan(c, MINE.formatted(8019)); var many = plan(c, MINE.formatted(77));
        say("%-32s %,7d쪽 %5.1fms  %,7d쪽 %5.1fms", index, few.pages(), few.ms(), many.pages(), many.ms());
    }
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS big_rides;
                CREATE TABLE big_rides(id bigint PRIMARY KEY, tenant_id text, user_id int, state text, created_at timestamptz, note text);
                INSERT INTO big_rides SELECT g, CASE WHEN g % 10 < 7 THEN 'A' ELSE 'B' END, CASE WHEN g % 20 = 0 THEN 77 ELSE 100 + (g * 7919::bigint) % 20000 END, CASE WHEN g > 999500 THEN 'ACTIVE' ELSE 'RETURNED' END,
                       timestamptz '2026-01-01' + g * interval '30 seconds', repeat('x', 60) FROM generate_series(1, 1000000) g; ANALYZE big_rides""");
            say("%-32s %14s  %14s", "인덱스", "U8019 (50건)", "U77 (5만 건)");
            // #region mine
            two(c, "없음");
            script(c, "CREATE INDEX by_time ON big_rides(created_at)");
            two(c, "(만든 때)");
            script(c, "DROP INDEX by_time; CREATE INDEX by_user ON big_rides(user_id)");
            two(c, "(사용자)");
            script(c, """
                CREATE INDEX mine ON big_rides
                  (tenant_id, user_id, created_at DESC, id DESC)""");
            two(c, "(지역, 사용자, 만든 때, 번호)");
            // #endregion
            script(c, "CREATE INDEX region ON big_rides(tenant_id, created_at DESC, id DESC)"); script(c, "VACUUM big_rides");
            say("");
            String list = "SELECT id, created_at, note FROM big_rides WHERE tenant_id = 'A' ORDER BY created_at DESC, id DESC ";
            show("첫 페이지", plan(c, list + "LIMIT 20"));
            show("5,000번째, 앞을 건너뛰기", plan(c, list + "LIMIT 20 OFFSET 99980"));
            var last = rows(c, list + "LIMIT 1 OFFSET 99979").getFirst().split(" \\| ");
            show("5,000번째, 마지막 줄 다음부터", plan(c, "SELECT id, created_at, note FROM big_rides WHERE tenant_id = 'A' AND (created_at, id) < ('" + last[1] + "', " + last[0] + ") ORDER BY created_at DESC, id DESC LIMIT 20"));
            say("%n표 %,dMB, 인덱스 모두 %,dMB", (Long) one(c, "SELECT pg_relation_size('big_rides') / 1000000"), (Long) one(c, "SELECT pg_indexes_size('big_rides') / 1000000"));
            java.nio.file.Files.writeString(java.nio.file.Path.of(".runtime/plan-18.txt"), plan(c, MINE.formatted(77)).text());
        }
    }
}
