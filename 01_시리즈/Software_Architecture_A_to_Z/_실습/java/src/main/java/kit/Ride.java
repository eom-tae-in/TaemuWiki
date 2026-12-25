package kit;

import java.time.Instant;
import javax.sql.DataSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import ride.RideApp;
import ride.delivery.Relay;
import ride.rental.PendingReturns;
import ride.rental.ReturnBike;
import ride.rewards.Credits;

/** 기준 코드(lab09)를 고치지 않고 그대로 켜서 써요. */
public final class Ride implements AutoCloseable {
    public static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z"), BEFORE = CUT.minusMillis(1);
    public final ConfigurableApplicationContext app;
    public final ReturnBike returns; public final PendingReturns pending; public final Credits credits; public final Relay relay;
    public final JdbcTemplate rental, rewards;

    public Ride() {
        app = new SpringApplicationBuilder(RideApp.class).web(WebApplicationType.NONE)
                .properties("spring.boot.enableautoconfiguration=false", "spring.main.banner-mode=off").run();
        returns = app.getBean(ReturnBike.class); pending = app.getBean(PendingReturns.class);
        credits = app.getBean(Credits.class); relay = app.getBean(Relay.class);
        rental = new JdbcTemplate(app.getBean("rentalDb", DataSource.class)); rewards = new JdbcTemplate(app.getBean("rewardDb", DataSource.class));
        reset();
    }

    /** 지역 A와 B에 R1, U1, B17을 하나씩. */
    public void reset() {
        for (String t : new String[]{"outbox", "rental"}) rental.update("DELETE FROM " + t);
        for (String t : new String[]{"reward_ledger", "inbox"}) rewards.update("DELETE FROM " + t);
        for (String t : new String[]{"A", "B"}) rental.update("INSERT INTO rental(tenant,rental_id,rider,bike) VALUES(?,'R1','U1','B17')", t);
    }

    public int balance(String tenant) { return rewards.queryForObject("SELECT 1000 + COALESCE(SUM(points),0) FROM reward_ledger WHERE tenant=? AND rider='U1'", Integer.class, tenant); }
    /** 아직 전달을 확인하지 못한 일. */
    public int waiting(String tenant) { return rental.queryForObject("SELECT COUNT(*) FROM outbox WHERE tenant=? AND NOT delivered", Integer.class, tenant); }
    public int count(JdbcTemplate db, String table) { return db.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class); }

    @Override public void close() { app.close(); }
}
