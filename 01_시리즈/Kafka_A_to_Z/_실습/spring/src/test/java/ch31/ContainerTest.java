package ch31;

import org.testcontainers.kafka.KafkaContainer;

/** 도커로 운영과 같은 버전의 브로커를 켜요. */
class ContainerTest extends BrokerTest {
    // #region container
    static final KafkaContainer broker = new KafkaContainer("apache/kafka:4.2.2")
            .withEnv("KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS", "0");
    static { broker.start(); }                     // 한 번 켜서 모든 시험이 함께 써요
    @Override String bs() { return broker.getBootstrapServers(); }
    // #endregion
}
