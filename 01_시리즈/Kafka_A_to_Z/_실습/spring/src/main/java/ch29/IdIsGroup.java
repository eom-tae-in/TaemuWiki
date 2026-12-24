package ch29;

import static lab.Lab.*;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;

/** id와 groupId를 적는 방법에 따라 그룹 이름이 어떻게 정해지는지 봐요. */
public class IdIsGroup {
    // #region listeners
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}")
        void a(String v) {}

        @KafkaListener(id = "push", topics = "${topic}")
        void b(String v) {}

        @KafkaListener(id = "mail", idIsGroup = false, topics = "${topic}")
        void c(String v) {}

        @KafkaListener(id = "stat", groupId = "stats", topics = "${topic}")
        void d(String v) {}
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        try (var app = new SpringApplicationBuilder(App.class).run("--topic=" + topic("id", 1), "--spring.kafka.consumer.group-id=moduta")) {
            say("yml의 group-id=moduta%n%s그룹", wide("리스너의 id", 24));
            app.getBean(KafkaListenerEndpointRegistry.class).getAllListenerContainers().stream()
                    .map(c -> wide(c.getListenerId().replaceAll(".*#", "(자동 이름)#"), 24) + c.getGroupId()).sorted().forEach(System.out::println);
        }
    }
}
