package ch01;

import lab.Db;
import lab.Lab;

import java.util.Arrays;
import java.util.HashMap;
import java.util.function.Supplier;

import static lab.Lab.say;

/** 값 하나를 얻는 데 드는 시간을 네 자리에서 재고, 캐시를 둘 때의 평균을 계산해요. */
public class CostOfHit {
    static final String BIKE = "SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'";
    static final String BUSY = """
            SELECT station_id, COUNT(*) n, ROUND(AVG(minutes),1) m FROM ride
            WHERE tenant_id = 'A' GROUP BY station_id ORDER BY n DESC LIMIT 5""";

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var db = Db.mysql("ch01")) {
            seed(db);
            var redis = lab.cmd();
            var map = new HashMap<String, String>();
            String key = "lab05:{A:B17}:cost";
            map.put(key, "7:AVAILABLE"); redis.set(key, "7:AVAILABLE");

            double local = median(2000, () -> map.get(key));
            double shared = median(2000, () -> redis.get(key));
            double byKey = median(2000, () -> db.one(BIKE));
            double busy = median(20, () -> db.one(BUSY));
            say("값 하나를 얻는 시간(가운데 값)");
            say("  프로세스 안의 Map     %8.4f ms", local);
            say("  Redis GET             %8.4f ms", shared);
            say("  MySQL 기본 키 조회     %8.4f ms", byKey);
            say("  MySQL 20만 건 집계    %8.4f ms", busy);
            // #region average
            for (var q : new Object[][]{{"기본 키 조회", byKey}, {"20만 건 집계", busy}}) {
                double origin = (double) q[1];
                say("%s: 캐시 없이 %.3f ms", q[0], origin);
                for (double hit : new double[]{0.95, 0.60}) {
                    double miss = shared + origin + shared;          // GET, 원본 조회, SET
                    double average = hit * shared + (1 - hit) * miss;
                    String verdict = average < origin
                            ? "%.1f배 빠름".formatted(origin / average) : "오히려 느림";
                    say("  적중률 %.0f%%면 평균 %.3f ms (%s)", hit * 100, average, verdict);
                }
                say("  본전이 되는 적중률: %.1f%%", 100 * (shared + shared) / (origin + shared));
            }
            // #endregion
        }
    }

    static double median(int n, Supplier<?> work) {
        for (int i = 0; i < Math.min(n, 500); i++) work.get();      // 몸 풀기. 재지 않아요
        var took = new long[n];
        for (int i = 0; i < n; i++) { long t = System.nanoTime(); work.get(); took[i] = System.nanoTime() - t; }
        Arrays.sort(took);
        return took[n / 2] / 1e6;
    }

    static void seed(Db db) {
        db.run("""
            CREATE TABLE bike (tenant_id VARCHAR(8), bike_id VARCHAR(24), bike_state VARCHAR(12), version_no INT, PRIMARY KEY (tenant_id, bike_id));
            INSERT INTO bike VALUES ('A','B17','AVAILABLE',7),('A','B18','AVAILABLE',7),('B','B17','AVAILABLE',7);
            CREATE TABLE ride (id INT PRIMARY KEY, tenant_id VARCHAR(8), station_id VARCHAR(8), minutes INT);
            SET SESSION cte_max_recursion_depth = 200001;
            INSERT INTO ride WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM n WHERE i < 200000)
              SELECT i, 'A', CONCAT('S', i % 40), 5 + i % 55 FROM n;
            """);
    }
}
