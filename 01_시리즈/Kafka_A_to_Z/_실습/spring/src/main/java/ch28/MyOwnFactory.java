package ch28;

import static lab.Lab.*;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.kafka.autoconfigure.ConcurrentKafkaListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.*;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.*;

/** 팩토리를 직접 만들면 yml의 리스너 설정이 조용히 사라져요. */
public class MyOwnFactory {
    @EnableAutoConfiguration
    static class Listener { @KafkaListener(id = "rewards", topics = "${topic}") void on(String v) {} }

    // #region wrong
    static class Wrong extends Listener {
        @Bean ConcurrentKafkaListenerContainerFactory<Object, Object>
                kafkaListenerContainerFactory(
                        ConsumerFactory<Object, Object> consumers) {
            var factory =
                    new ConcurrentKafkaListenerContainerFactory<Object, Object>();
            factory.setConsumerFactory(consumers);
            factory.setRecordInterceptor((r, c) -> r);          // 이것 하나 넣으려고
            return factory;
        }
    }
    // #endregion

    // #region right
    static class Right extends Listener {
        @Bean ConcurrentKafkaListenerContainerFactory<Object, Object>
                kafkaListenerContainerFactory(
                        ConsumerFactory<Object, Object> consumers,
                        ConcurrentKafkaListenerContainerFactoryConfigurer boot) {
            var factory =
                    new ConcurrentKafkaListenerContainerFactory<Object, Object>();
            boot.configure(factory, consumers);                 // yml의 값을 먼저 채워요
            factory.setRecordInterceptor((r, c) -> r);
            return factory;
        }
    }
    // #endregion

    // #region simplest
    static class Simplest extends Listener {
        @Bean RecordInterceptor<Object, Object> interceptor() {
            return (r, c) -> r;          // 빈 하나만 있으면 Boot가 알아서 끼워요
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String topic = topic("own", 3);
        say("yml에 적은 값: ack-mode=record, concurrency=3%n");
        for (Class<?> config : new Class<?>[] {Wrong.class, Right.class, Simplest.class}) {
            try (var app = new SpringApplicationBuilder(config).run("--topic=" + topic,
                    "--spring.kafka.listener.ack-mode=record", "--spring.kafka.listener.concurrency=3",
                    "--spring.kafka.consumer.group-id=own")) {
                var c = (ConcurrentMessageListenerContainer<?, ?>) app.getBean(KafkaListenerEndpointRegistry.class).getListenerContainer("rewards");
                say("%-8s ack-mode=%-6s concurrency=%d", config.getSimpleName(), c.getContainerProperties().getAckMode(), c.getConcurrency());
            }
        }
    }
}
