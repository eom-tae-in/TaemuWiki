package pebble.lab;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/** 실험마다 데이터를 처음 상태로 되돌려요. 여기서 실행한 SQL은 관측 기록에 넣지 않아요. */
public final class LabData {

    private LabData() {}

    public static void reset(JdbcTemplate jdbc) {
        SqlTrace.verify(() -> {
            for (String table : new String[] {"payment_attempt", "rental", "station", "approval", "bike"}) {
                jdbc.update("delete from " + table);
            }
            new ResourceDatabasePopulator(new ClassPathResource("db/seed/stats.sql"), new ClassPathResource("db/seed/bike.sql"))
                    .execute(jdbc.getDataSource());
            return null;
        });
        SqlTrace.clear();
    }
}
