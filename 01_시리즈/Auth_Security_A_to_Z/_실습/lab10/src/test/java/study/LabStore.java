package study;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.*;

@Configuration(proxyBeanMethods = false)
class LabStore {
    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase localDb() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                .setType(EmbeddedDatabaseType.H2).addScript("lab.sql").build();
    }

    @Bean
    JdbcTemplate db(EmbeddedDatabase dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
