package cafe.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 운영과 같은 종류의 진짜 DB. 테스트가 끝나면 컨테이너째 사라져요. */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresContainer {
    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:17-alpine");
    }
}
