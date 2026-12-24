package ch28.first;

import static lab.Lab.*;

import java.util.concurrent.*;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;

/** 가장 작은 Boot 앱. 토픽을 만들고, 반납 한 건을 보내고, 리스너가 받아요. */
// #region app
@SpringBootApplication
public class FirstApp {
    static final String TOPIC = "lab06-boot-first";

    @Bean NewTopic returns() {                     // 켤 때 토픽이 없으면 만들어요
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }

    final KafkaTemplate<String, String> template;
    FirstApp(KafkaTemplate<String, String> template) {      // Boot가 넣어 줘요
        this.template = template;
    }

    static final CompletableFuture<String> got = new CompletableFuture<>();

    @KafkaListener(topics = TOPIC, groupId = "rewards-first")
    void onReturn(ConsumerRecord<String, String> r) {
        got.complete(r.key() + "|" + r.value() + "  (스레드 "
                + Thread.currentThread().getName() + ")");
    }

    public static void main(String[] args) throws Exception {
        try (var app = SpringApplication.run(FirstApp.class, args)) {
            var template = app.getBean(FirstApp.class).template;
            var sent = template.send(TOPIC, "A:R1", "E1,200")
                    .get(20, TimeUnit.SECONDS);
            say("보냄   %s", sent.getRecordMetadata());
            say("받음   %s", got.get(35, TimeUnit.SECONDS));
            await(15, "위치 저장",
                    () -> saved("rewards-first", TOPIC, 0) != null);
            say("저장한 위치   %d", saved("rewards-first", TOPIC, 0));
        }
    }
}
// #endregion
