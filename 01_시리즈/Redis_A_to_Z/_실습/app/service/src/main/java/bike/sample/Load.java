package bike.sample;

import bike.map.MapView;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 켤 때 bike.sample=true이고 대여소 표가 비어 있으면 연습용 도시를 넣어요. */
@Component
@ConditionalOnProperty("bike.sample")
class Load implements ApplicationRunner {
    private final JdbcTemplate db;
    Load(JdbcTemplate db) { this.db = db; }
    @Override public void run(ApplicationArguments args) {
        if (db.queryForObject("SELECT COUNT(*) FROM station", Integer.class) > 0) return;
        for (String one : new Town(44).sql("A", MapView.GRID).split(";\\s*(?:\\R|$)")) db.execute(one);
        db.update("INSERT INTO bike VALUES ('A','B17','AVAILABLE',7),('A','B18','AVAILABLE',7),('B','B17','AVAILABLE',7)");
        db.update("INSERT INTO rider VALUES ('A','U1'),('A','U2'),('B','U9')");
    }
}
