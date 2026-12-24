package ch31;

import org.springframework.kafka.test.EmbeddedKafkaKraftBroker;

/** 시험하는 자바 프로세스 안에서 브로커를 켜요. */
class EmbeddedTest extends BrokerTest {
    // #region embedded
    static final EmbeddedKafkaKraftBroker broker =
            new EmbeddedKafkaKraftBroker(1, 1);
    static {                                       // 한 번 켜서 모든 시험이 함께 써요
        if (Boolean.getBoolean("strict"))          // 운영과 같게: 토픽을 저절로 만들지 않기
            broker.brokerProperty("auto.create.topics.enable", "false");
        broker.brokerProperty("group.initial.rebalance.delay.ms", "0");
        broker.afterPropertiesSet();
    }
    @Override String bs() { return broker.getBrokersAsString(); }
    // #endregion
}
