package ch28;

import static lab.Lab.*;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.*;

/** spring-kafka만 있고 Boot의 kafka 모듈이 없으면 무엇이 생기지 않을까요? */
public class OnlyTheLibrary {
    @EnableAutoConfiguration
    static class App { @KafkaListener(id = "rewards", topics = "lab06-returns") void on(String v) {} }

    public static void main(String[] args) {
        try (var app = new SpringApplicationBuilder(App.class).run()) {
            say("앱은 켜졌어요. 오류도 경고도 없어요.");
            say("KafkaTemplate 빈 %d개, ConsumerFactory 빈 %d개", app.getBeanNamesForType(KafkaTemplate.class).length, app.getBeanNamesForType(ConsumerFactory.class).length);
            say("리스너 등록소 %d개", app.getBeanNamesForType(org.springframework.kafka.config.KafkaListenerEndpointRegistry.class).length);
        }
    }
}
