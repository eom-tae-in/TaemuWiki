package message;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mysql.MySQLContainer;

/** 진짜 MySQL과 Kafka를 JVM에서 하나씩만 띄워요. */
@TestConfiguration(proxyBeanMethods = false)
public class Containers {
    public static final MySQLContainer DB = new MySQLContainer("mysql:8.4");
    public static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.1.1");
    @Bean @ServiceConnection MySQLContainer mysql() { return DB; }
    @Bean @ServiceConnection KafkaContainer kafka() { return KAFKA; }
}
