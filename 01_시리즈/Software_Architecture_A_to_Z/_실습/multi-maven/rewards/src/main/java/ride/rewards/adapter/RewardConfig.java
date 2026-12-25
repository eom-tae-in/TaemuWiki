package ride.rewards.adapter;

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
import ride.rewards.Credits;
import ride.rewards.application.PostReward;
import ride.rewards.domain.ReturnPolicy;

@Configuration(proxyBeanMethods = false)
class RewardConfig {
    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase rewardDb() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                .setType(EmbeddedDatabaseType.H2).addScript("rewards.sql").build();
    }

    @Bean
    Credits credits(@Qualifier("rewardDb") DataSource ds) {
        var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        var store = new JdbcRewardBook(new JdbcTemplate(ds));
        var useCase = new PostReward(store, new ReturnPolicy());
        return event -> tx.execute(status -> useCase.post(event));
    }
}
