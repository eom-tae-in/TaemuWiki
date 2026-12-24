package bike;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 진짜 PostgreSQL. MySqlConfig와 바꿔 끼워요. */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresConfig {
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17");
    @Bean @ServiceConnection PostgreSQLContainer postgres() { return DB; }
}
