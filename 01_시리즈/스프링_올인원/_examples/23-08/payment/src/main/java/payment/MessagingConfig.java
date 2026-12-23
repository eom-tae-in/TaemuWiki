package payment;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin.NewTopics;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJacksonJsonMessageConverter;
import org.springframework.util.backoff.ExponentialBackOff;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class MessagingConfig {
    @Bean
    NewTopics topics() {
        return new NewTopics(TopicBuilder.name("payments").partitions(3).build(),
                TopicBuilder.name("orders-payment-dlt").partitions(3).build());
    }

    @Bean
    RecordMessageConverter messageConverter(JsonMapper json) {
        return new StringJacksonJsonMessageConverter(json);
    }

    /** 우리 DB가 잠깐 아플 때를 위한 재시도예요. 카드사가 아픈 건 PaymentWorker가 맡아요. */
    @Bean
    DefaultErrorHandler errorHandler(KafkaOperations<String, String> kafka) {
        var backOff = new ExponentialBackOff(200, 3);
        backOff.setMaxAttempts(5);
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafka,
                (message, e) -> new TopicPartition("orders-payment-dlt", message.partition())), backOff);
    }
}
