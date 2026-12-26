package ride;

import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

/** 소속과 대여를 담은 DB. 켤 때마다 새로 만들어져요. */
@Configuration(proxyBeanMethods = false)
public class Store {
    @Bean public DataSource dataSource() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build();
    }
    @Bean public JdbcTemplate db(DataSource dataSource) { var db = new JdbcTemplate(dataSource); reset(db); return db; }

    public static void reset(JdbcTemplate db) {
        for (String s : """
                DROP TABLE IF EXISTS rental; DROP TABLE IF EXISTS membership;
                CREATE TABLE membership (
                  issuer VARCHAR(128), subject_id VARCHAR(40), tenant VARCHAR(32),
                  app_role VARCHAR(16) NOT NULL, active BOOLEAN NOT NULL,
                  PRIMARY KEY (issuer, subject_id, tenant));
                CREATE TABLE rental (
                  tenant VARCHAR(32), rental_id VARCHAR(32),
                  owner_issuer VARCHAR(128) NOT NULL, owner_id VARCHAR(40) NOT NULL,
                  bike VARCHAR(32) NOT NULL, requested BOOLEAN DEFAULT FALSE NOT NULL,
                  PRIMARY KEY (tenant, rental_id))""".split(";")) db.execute(s);
        for (String[] m : new String[][]{{"u1", "A", "RIDER"}, {"u2", "A", "RIDER"}, {"m1", "A", "MANAGER"}, {"u3", "B", "RIDER"}})
            db.update("INSERT INTO membership VALUES (?,?,?,?,TRUE)", Ride.ISSUER, m[0], m[1], m[2]);
        for (String[] r : new String[][]{{"A", "R1", "u1", "B17"}, {"A", "R2", "u2", "B28"}, {"B", "R1", "u3", "B93"}})
            db.update("INSERT INTO rental(tenant,rental_id,owner_issuer,owner_id,bike) VALUES (?,?,?,?,?)", r[0], r[1], Ride.ISSUER, r[2], r[3]);
    }

    /** 반납 요청이 적힌 대여의 수. */
    public static int requested(JdbcTemplate db) { return db.queryForObject("SELECT COUNT(*) FROM rental WHERE requested", Integer.class); }
    /** 소속을 끝내거나 되살려요. */
    public static int member(JdbcTemplate db, String who, String tenant, boolean active) {
        return db.update("UPDATE membership SET active=? WHERE subject_id=? AND tenant=?", active, who, tenant);
    }
}
