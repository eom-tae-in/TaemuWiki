package ch28;

import static lab.Lab.*;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.*;
import org.apache.kafka.clients.admin.NewTopic;

/** 브로커가 없거나 토픽이 없을 때도 앱은 켜질까요? */
public class StartsAnyway {
    @EnableAutoConfiguration
    static class App { @KafkaListener(id = "rewards", topics = "${topic}") void on(String v) {} }

    static class WithTopic extends App {
        @Bean NewTopic mine() { return TopicBuilder.name("lab06-nobody").partitions(1).build(); }
    }

    public static void main(String[] args) {
        String nobody = "--spring.kafka.bootstrap-servers=127.0.0.1:9";
        String quick = "--spring.kafka.admin.properties.default.api.timeout.ms=2000";
        String quick2 = "--spring.kafka.admin.properties.request.timeout.ms=1000";
        attempt("브로커 없음", WithTopic.class, "--topic=lab06-nobody", nobody, quick, quick2);
        attempt("브로커 없음 + admin.fail-fast", WithTopic.class, "--topic=lab06-nobody", nobody, quick, quick2, "--spring.kafka.admin.fail-fast=true");
        attempt("토픽 없음", App.class, "--topic=lab06-typo");
        attempt("토픽 없음 + missing-topics-fatal", App.class, "--topic=lab06-typo", "--spring.kafka.listener.missing-topics-fatal=true");
    }

    static void attempt(String what, Class<?> config, String... args) {
        long t = System.nanoTime();
        try (var app = new SpringApplicationBuilder(config).properties("logging.level.root=off").run(args)) {
            var c = app.getBean(KafkaListenerEndpointRegistry.class).getListenerContainer("rewards");
            say("%s켜짐 (%.1f초) 리스너 켜짐=%s, 맡은 파티션 %d개", wide(what, 34), (System.nanoTime() - t) / 1e9, c.isRunning(), c.getAssignedPartitions().size());
        } catch (Exception e) {
            Throwable root = e; while (root.getCause() != null && root.getCause() != root) root = root.getCause();
            say("%s안 켜짐%n    %s", wide(what, 34), root.getMessage().lines().findFirst().orElse(""));
        }
    }
}
