package bike;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

// #region mysql
/** 진짜 MySQL을 컨테이너로 띄워 연결 정보까지 넣어 줘요. */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlConfig {
    static final MySQLContainer DB = new MySQLContainer("mysql:8.4");      // JVM에서 하나만

    @Bean @ServiceConnection MySQLContainer mysql() { return DB; }
    // #endregion

    /** 관리자로 붙어요. 잠금을 들여다볼 때만 써요. */
    public static JdbcClient root() {
        return JdbcClient.create(new DriverManagerDataSource(DB.getJdbcUrl(), "root", DB.getPassword()));
    }
}
