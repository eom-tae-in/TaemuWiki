package mini.autoconfig;

import javax.sql.DataSource;
import mini.Annotations.Bean;
import mini.Annotations.ConditionalOnClass;
import mini.Annotations.ConditionalOnMissingBean;
import mini.Annotations.Configuration;
import mini.Annotations.Value;

/** 드라이버가 클래스 경로에 있고, 사용자가 DataSource를 직접 만들지 않았을 때만 DataSource를 만들어 줘요. */
@Configuration
@ConditionalOnClass("fakedb.Driver")
public class DataSourceAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(DataSource.class)
    public DataSource dataSource(@Value("${mini.datasource.url:fakedb:mem:default}") String url) {
        return new SimpleDataSource(url, "fakedb.Driver");
    }
}
