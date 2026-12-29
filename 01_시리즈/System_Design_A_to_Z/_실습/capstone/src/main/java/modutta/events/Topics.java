package modutta.events;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

/** 사건이 지나는 길과, 처리하지 못한 사건의 행방을 정해요. */
@Configuration
@ConditionalOnProperty(name = "modutta.events", havingValue = "kafka")
public class Topics {
    public static final String RIDES = "ride-events", DEAD = "ride-events-dlt";
    @Bean NewTopic rides() { return TopicBuilder.name(RIDES).partitions(3).replicas(1).build(); }   // 실습은 한 대. 운영은 복제본 셋
    @Bean NewTopic dead() { return TopicBuilder.name(DEAD).partitions(3).replicas(1).build(); }

    // #region dead
    /** 0.2초 간격으로 두 번 더 해 보고, 그래도 안 되면 옆으로 치우고 다음으로 가요. */
    @Bean DefaultErrorHandler errors(KafkaTemplate<String, String> kafka) {
        return new DefaultErrorHandler(
            new DeadLetterPublishingRecoverer(kafka), new FixedBackOff(200, 2));
    }
    // #endregion
}
