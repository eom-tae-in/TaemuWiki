package moduta;

import static moduta.Db.*;

/** 합계로는 못 찾는 오류를 건별로 맞춰 찾아요. */
class Reconcile {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("reconcile.sql");
            say("합계: 줘야 할 것 %d점, 준 것 %d점", db.jdbc.sql("SELECT SUM(points) FROM should_pay").query(Integer.class).single(), db.jdbc.sql("SELECT SUM(points) FROM paid_log").query(Integer.class).single());
            // #region check
            var wrong = db.jdbc.sql("""
                    SELECT ride_id, SUM(must_pay) AS must_pay,
                           SUM(paid) AS paid, SUM(times) AS times
                    FROM (SELECT ride_id, points AS must_pay,
                                 0 AS paid, 0 AS times FROM should_pay
                          UNION ALL
                          SELECT ride_id, 0, points, 1 FROM paid_log) both_sides
                    GROUP BY ride_id
                    HAVING SUM(must_pay) <> SUM(paid) OR SUM(times) <> 1
                    ORDER BY ride_id
                    """).query().listOfRows();
            // #endregion
            for (var r : wrong) say("%s: 줘야 할 것 %s점, 준 것 %s점, %s번", r.get("ride_id"), r.get("must_pay"), r.get("paid"), r.get("times"));
            must(wrong.size() == 4, "R1, R2, R3, R9");
        });
    }
}
