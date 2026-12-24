package cafe.common;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin.NewTopics;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJacksonJsonMessageConverter;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.ExponentialBackOff;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableScheduling
public class MessagingConfig {
    @Bean
    NewTopics topics() {
        return new NewTopics(TopicBuilder.name("orders").partitions(3).build(),
                TopicBuilder.name("orders-dlt").partitions(3).build(),
                TopicBuilder.name("payments").partitions(3).build(),      // 결제 서비스도 똑같이 적어요. 먼저 뜬 쪽이 만들어요
                TopicBuilder.name("payments-dlt").partitions(3).build());
    }

    /** 받은 JSON 글자를 리스너가 원하는 타입으로 바꿔요. 메시지에 자바 클래스 이름이 안 들어가요. */
    @Bean
    RecordMessageConverter messageConverter(JsonMapper json) {
        return new StringJacksonJsonMessageConverter(json);
    }

    /** 세 번 더 해 보고, 그래도 안 되면 따로 빼 두고 다음으로 넘어가요. */
    @Bean
    DefaultErrorHandler errorHandler(KafkaOperations<String, String> kafka, MeterRegistry metrics) {
        var backOff = new ExponentialBackOff(200, 3);
        backOff.setMaxAttempts(3);
        var toDeadLetters = new DeadLetterPublishingRecoverer(kafka);
        Counter deadLetters = Counter.builder("cafe.dead.letters").description("따로 빼 둔 편지").register(metrics);   // 0부터 보여야 첫 건도 알아채요
        return new DefaultErrorHandler((message, e) -> {
            toDeadLetters.accept(message, e);
            deadLetters.increment();
        }, backOff);
    }
}
