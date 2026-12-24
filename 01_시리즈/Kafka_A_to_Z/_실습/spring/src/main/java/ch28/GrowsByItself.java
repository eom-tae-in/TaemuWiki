package ch28;

import static lab.Lab.*;

import java.util.List;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;

/** 이미 있는 토픽의 파티션 수를 코드에서 3에서 6으로 고치고 배포해요. */
public class GrowsByItself {
    // #region bean
    @EnableAutoConfiguration
    static class App {
        @Bean NewTopic returns(@Value("${topic}") String name) {
            return TopicBuilder.name(name).partitions(6).build();      // 어제까지는 3이었어요
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String topic = topic("grow", 3);
        look("배포 전", topic);
        try (var app = new SpringApplicationBuilder(App.class).run("--topic=" + topic)) { look("배포 후", topic); }
    }

    static void look(String when, String topic) throws Exception {
        try (var p = producer()) {
            p.partitionsFor(topic);
            var line = new StringBuilder();
            for (String ride : List.of("A:R1", "A:R2", "A:R3", "A:R4")) line.append(ride).append("→").append(send(p, topic, null, ride, "E").partition()).append("번  ");
            say("%s: 파티션 %d개, %s", when, p.partitionsFor(topic).size(), line);
        }
    }
}
