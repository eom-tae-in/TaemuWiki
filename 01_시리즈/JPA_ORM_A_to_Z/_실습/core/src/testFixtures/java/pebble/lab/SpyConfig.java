package pebble.lab;

import javax.sql.DataSource;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** 테스트에서만 DataSource 빈을 JdbcSpy로 감싸요. 운영 코드에는 들어가지 않아요. */
@TestConfiguration(proxyBeanMethods = false)
public class SpyConfig {

    @Bean
    static BeanPostProcessor jdbcSpy() {
        return new BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean, String name) {
                return bean instanceof DataSource ds ? JdbcSpy.wrap(ds) : bean;
            }
        };
    }
}
