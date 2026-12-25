package reward;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.*;

/** 따로 뜨는 보상 서비스. 대여 앱의 코드를 하나도 가져오지 않아요. */
@SpringBootApplication
public class RewardApp {
    @Bean DataSource db(@Value("${db.reward}") String url) {
        var ds = DataSourceBuilder.create().url(url).build();
        DatabasePopulatorUtils.execute(new ResourceDatabasePopulator(new ClassPathResource("reward.sql")), ds);
        return ds;
    }
    public static void main(String[] args) {
        var app = SpringApplication.run(RewardApp.class, args);
        System.out.println("PORT " + app.getEnvironment().getProperty("local.server.port"));
    }
}
