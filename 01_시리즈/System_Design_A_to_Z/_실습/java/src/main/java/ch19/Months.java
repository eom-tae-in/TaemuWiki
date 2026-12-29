package ch19;

import static lab.Lab.*;

import java.sql.Connection;

/** 1년 치 대여 120만 건을 한 표에 둘 때와 달마다 나눠 둘 때. 한 달 통계와 오래된 달 지우기를 견줘요. */
public class Months {
    interface Job { void go() throws Exception; }
    static void time(Connection c, String what, Job job) throws Exception {
        long wal = wal(c), t = System.nanoTime(); job.go(); double ms = (System.nanoTime() - t) / 1e6;
        say("%-26s %8.1fms   변경 기록 %,8dKB", what, ms, (wal(c) - wal) / 1000);
    }
    static long wal(Connection c) throws Exception { return ((Number) one(c, "SELECT pg_wal_lsn_diff(pg_current_wal_lsn(), '0/0')")).longValue(); }
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS one_table, by_month;
                CREATE TABLE one_table(id bigint, station int, at timestamptz NOT NULL, note text);
                INSERT INTO one_table SELECT g, g % 300, timestamptz '2026-01-01' + g * interval '26 seconds', repeat('x', 60) FROM generate_series(1, 1200000) g;
                CREATE INDEX ON one_table(at); CREATE INDEX ON one_table(id)""");
            // #region make
            script(c, """
                CREATE TABLE by_month(id bigint, station int,
                                      at timestamptz NOT NULL, note text)
                  PARTITION BY RANGE (at)""");
            for (int m = 1; m <= 12; m++) script(c, """
                CREATE TABLE by_month_%02d PARTITION OF by_month
                  FOR VALUES FROM ('2026-%02d-01') TO ('%s-01')"""
                .formatted(m, m, m == 12 ? "2027-01" : "2026-%02d".formatted(m + 1)));
            // #endregion
            script(c, "INSERT INTO by_month SELECT * FROM one_table; CREATE INDEX ON by_month(at); CREATE INDEX ON by_month(id)"); script(c, "VACUUM ANALYZE");
            String june = "WHERE at >= '2026-06-01' AND at < '2026-07-01'";
            var whole = plan(c, "SELECT station, count(*) FROM one_table " + june + " GROUP BY station"); var part = plan(c, "SELECT station, count(*) FROM by_month " + june + " GROUP BY station");
            say("[6월 통계]"); say("%-26s %,6d쪽  %6.1fms", "한 표", whole.pages(), whole.ms()); say("%-26s %,6d쪽  %6.1fms   읽은 조각 %d개", "달마다 나눈 표", part.pages(), part.ms(), part.text().split("by_month_\\d\\d ").length - 1);
            var one = plan(c, "SELECT * FROM one_table WHERE id = 777777"); var id = plan(c, "SELECT * FROM by_month WHERE id = 777777");
            say("[날짜 없이 번호로만 찾기]"); say("%-26s %,6d쪽  %6.2fms", "한 표", one.pages(), one.ms()); say("%-26s %,6d쪽  %6.2fms   읽은 조각 %d개", "달마다 나눈 표", id.pages(), id.ms(), id.text().split("by_month_\\d\\d ").length - 1);
            say("[1월 지우기]");
            time(c, "한 표에서 DELETE", () -> write(c, "DELETE FROM one_table WHERE at < '2026-02-01'"));
            time(c, "조각을 통째로 DROP", () -> script(c, "DROP TABLE by_month_01"));
        }
    }
}
