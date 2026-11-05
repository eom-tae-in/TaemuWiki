package shop;

import javax.sql.DataSource;
import mini.Annotations.Bean;
import mini.Annotations.Configuration;
import mini.autoconfig.SimpleDataSource;

/** 사용자가 DataSource를 직접 정의하면 자동 설정은 물러나요(back off). */
@Configuration
public class MyDataSourceConfig {
    @Bean
    public DataSource dataSource() {
        return new SimpleDataSource("user:custom", "my.Driver");
    }
}
