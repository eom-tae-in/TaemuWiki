package ride.rental.adapter;

import java.time.InstantSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;
import ride.rental.application.RideDesk;

@Configuration(proxyBeanMethods = false)
class RentalConfig {
    @Bean DataSource rentalDb(@Value("${db.rental}") String url) {
        var ds = DataSourceBuilder.create().url(url).build();
        DatabasePopulatorUtils.execute(new ResourceDatabasePopulator(new ClassPathResource("rental.sql")), ds);
        return ds;
    }
    @Bean JdbcRentals rentals(@Qualifier("rentalDb") DataSource ds) { return new JdbcRentals(new JdbcTemplate(ds)); }
    @Bean RideDesk rideDesk(JdbcRentals store, InstantSource clock, @Qualifier("rentalDb") DataSource ds) {
        return new RideDesk(store, clock, new TransactionTemplate(new DataSourceTransactionManager(ds)));
    }
    @Bean Patience patience(RideDesk desk) { return new Patience(desk); }
    record Patience(RideDesk desk) {
        @Scheduled(fixedDelay = 100) public void look() { desk.markUnknown(); }
    }
}
