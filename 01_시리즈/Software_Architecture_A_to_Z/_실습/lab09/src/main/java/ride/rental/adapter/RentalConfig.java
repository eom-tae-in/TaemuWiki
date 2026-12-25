package ride.rental.adapter;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.support.TransactionTemplate;
import ride.rental.ReturnBike;
import ride.rental.application.CloseRental;

@Configuration(proxyBeanMethods = false)
class RentalConfig {
    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase rentalDb() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                .setType(EmbeddedDatabaseType.H2).addScript("rental.sql").build();
    }

    @Bean
    JdbcReturns jdbcReturns(@Qualifier("rentalDb") DataSource ds) {
        return new JdbcReturns(new JdbcTemplate(ds));
    }

    @Bean
    ReturnBike returnBike(@Qualifier("rentalDb") DataSource ds, JdbcReturns store) {
        var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        var useCase = new CloseRental(store);
        return (tenant, id, event, time) ->
                tx.execute(status -> useCase.close(tenant, id, event, time));
    }
}
