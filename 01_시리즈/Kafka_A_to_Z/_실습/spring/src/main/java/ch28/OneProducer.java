package ch28;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.producer.Producer;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.*;

/** KafkaTemplate이 만든 프로듀서와, 리스너가 만든 소비자의 수를 세요. */
public class OneProducer {
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(id = "count", topics = "${topic}", concurrency = "3")
        void on(String v) {}
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        String topic = topic("one", 3);
        Set<String> producers = ConcurrentHashMap.newKeySet(), consumers = ConcurrentHashMap.newKeySet();
        try (var app = new SpringApplicationBuilder(App.class).run("--topic=" + topic, "--spring.kafka.listener.auto-startup=false")) {
            var read = (DefaultKafkaConsumerFactory<String, String>) app.getBean(ConsumerFactory.class);
            read.addListener(new ConsumerFactory.Listener<>() {
                @Override public void consumerAdded(String id, Consumer<String, String> c) { consumers.add(id); } });
            app.getBean(KafkaListenerEndpointRegistry.class).start();
            var factory = (DefaultKafkaProducerFactory<String, String>) app.getBean(ProducerFactory.class);
            factory.addListener(new ProducerFactory.Listener<>() {
                @Override public void producerAdded(String id, Producer<String, String> p) { producers.add(id); } });
            KafkaTemplate<String, String> template = app.getBean(KafkaTemplate.class);
            // #region send
            try (var pool = Executors.newFixedThreadPool(8)) {      // 요청 스레드 8개
                for (int i = 0; i < 800; i++) {
                    String ride = "A:R" + i;
                    pool.submit(() -> template.send(topic, ride, "E1,200"));
                }
            }
            template.flush();
            // #endregion
            say("스레드 8개에서 800건을 보냄: 프로듀서 %d개", producers.size());
            await(10, "소비자 셋", () -> consumers.size() == 3);
            say("concurrency=3 리스너: 소비자 %d개", consumers.size());
        }
    }
}
