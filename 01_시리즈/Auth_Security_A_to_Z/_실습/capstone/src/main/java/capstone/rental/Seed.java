package capstone.rental;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 지어낸 지역과 대여. A와 B에 같은 번호 R1과 B1이 있어요. */
@Component
class Seed implements CommandLineRunner {
    private final JdbcTemplate db;
    Seed(JdbcTemplate db) { this.db = db; }
    @Override public void run(String... args) {
        if (db.queryForObject("SELECT COUNT(*) FROM region", Integer.class) > 0) return;
        for (String s : """
                INSERT INTO region (id) VALUES ('A'), ('B');
                INSERT INTO membership VALUES
                  ('u1','A','RIDER',DATEADD(DAY,365,CURRENT_TIMESTAMP)),
                  ('u2','A','RIDER',DATEADD(DAY,365,CURRENT_TIMESTAMP)),
                  ('u3','B','RIDER',DATEADD(DAY,365,CURRENT_TIMESTAMP)),
                  ('m1','A','MANAGER',DATEADD(DAY,365,CURRENT_TIMESTAMP)),
                  ('m3','B','MANAGER',DATEADD(DAY,365,CURRENT_TIMESTAMP));
                INSERT INTO bike (region, id, state, place) VALUES
                  ('A','B1','RENTED','시청'),('A','B2','RENTED','시청'),('A','B3','FREE','도서관'),
                  ('A','B4','FREE','공원'),('A','B5','FREE','공원'),('A','B6','FREE','시장'),
                  ('A','B7','FREE','시장'),('A','B8','FREE','시장'),('B','B1','RENTED','역');
                INSERT INTO rental (region, id, owner, bike, ask_key, state, started_at) VALUES
                  ('A','R1','u1','B1','seed-1','ACTIVE',DATEADD(MINUTE,-20,CURRENT_TIMESTAMP)),
                  ('A','R2','u2','B2','seed-2','ACTIVE',DATEADD(MINUTE,-10,CURRENT_TIMESTAMP)),
                  ('B','R1','u3','B1','seed-3','ACTIVE',DATEADD(MINUTE,-5,CURRENT_TIMESTAMP));
                INSERT INTO compensation VALUES ('A','C1','u1',500,'고장 자전거 보상','브레이크 확인함'),('A','C2','u2',300,'요금 정정',NULL),('B','C1','u3',700,'요금 정정',NULL);
                INSERT INTO job (region, id, tech, bike, to_place, until_at) VALUES
                  ('A','J1','t1','B4','시청',DATEADD(HOUR,4,CURRENT_TIMESTAMP)),
                  ('A','J2','t1','B5','시청',DATEADD(HOUR,-1,CURRENT_TIMESTAMP)),
                  ('A','J3','t9','B6','시청',DATEADD(HOUR,4,CURRENT_TIMESTAMP))""".split(";\n")) db.execute(s);
    }
}
