package ch46;

import boot.Boot;
import lab.*;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 정산 실험이 함께 쓰는 밤. 반납 표를 채우고 서비스를 켜요. */
final class Night {
    static final LocalDate DAY = LocalDate.of(2026, 12, 23);
    static Db fresh(String schema, int rides, int riders) throws Exception {
        return Db.mysql(schema, 10).run(Files.readString(Path.of("app/service/src/main/resources/schema.sql")))
                .run("INSERT INTO ride WITH RECURSIVE n AS (SELECT /*+ SET_VAR(cte_max_recursion_depth=100000) */ 1 i UNION ALL SELECT i + 1 FROM n WHERE i < " + rides + ") SELECT 'A', CONCAT('T', LPAD(i, 5, '0')), CONCAT('U', 1 + i % " + riders + "), '2026-12-23 00:00:00' + INTERVAL i * 8 SECOND FROM n");
    }
    static ConfigurableApplicationContext service(int redis, Db db, String... props) {
        var all = new ArrayList<>(List.of("bike.relay.on=false", "bike.settle.lease=2", "spring.data.redis.timeout=300ms")); all.addAll(List.of(props));
        return Boot.start(redis, db, bike.BikeApplication.class, all.toArray(String[]::new));
    }
    static String sums(Db db) { return db.one("SELECT CONCAT('원장 ', (SELECT COUNT(*) FROM reward), '줄, 잔액 합 ', FORMAT(COALESCE((SELECT SUM(points) FROM balance), 0), 0), '점')"); }
}
