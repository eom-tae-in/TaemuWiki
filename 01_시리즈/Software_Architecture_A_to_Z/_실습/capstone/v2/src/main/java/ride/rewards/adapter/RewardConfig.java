package ride.rewards.adapter;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.*;
import org.springframework.transaction.support.TransactionTemplate;
import ride.rewards.*;
import ride.rewards.application.PostReward;
import ride.rewards.domain.ReturnPolicy;

@Configuration(proxyBeanMethods = false)
class RewardConfig {
    @Bean DataSource rewardDb(@Value("${db.rewards}") String url) {
        var ds = DataSourceBuilder.create().url(url).build();
        DatabasePopulatorUtils.execute(new ResourceDatabasePopulator(new ClassPathResource("rewards.sql")), ds);
        return ds;
    }
    @Bean Credits credits(@Qualifier("rewardDb") DataSource ds) {
        var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        var useCase = new PostReward(new JdbcRewardBook(new JdbcTemplate(ds)), new ReturnPolicy());
        return event -> tx.execute(status -> useCase.post(event));
    }
    @Bean MyRewards myRewards(@Qualifier("rewardDb") DataSource ds) { return new JdbcMyRewards(new JdbcTemplate(ds)); }
}
