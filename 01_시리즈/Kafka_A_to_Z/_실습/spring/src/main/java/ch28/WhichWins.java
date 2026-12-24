package ch28;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;

/** 같은 설정을 세 곳에 적으면 어느 것이 이길까요? 소비자가 실제로 받은 값을 봐요. */
public class WhichWins {
    /** 소비자가 만들어질 때 받은 설정을 그대로 보여 줘요. */
    public static class Peek implements ConsumerInterceptor<Object, Object> {
        static volatile Object seen;
        @Override public void configure(Map<String, ?> all) { seen = all.get("max.poll.records"); }
        @Override public ConsumerRecords<Object, Object> onConsume(ConsumerRecords<Object, Object> r) { return r; }
        @Override public void onCommit(Map<TopicPartition, OffsetAndMetadata> o) {}
        @Override public void close() {}
    }

    // #region apps
    @EnableAutoConfiguration
    static class Plain {
        @KafkaListener(id = "plain", topics = "${topic}")
        void on(String v) {}
    }

    @EnableAutoConfiguration
    static class OnListener {
        @KafkaListener(id = "own", topics = "${topic}",
                properties = "max.poll.records=10")          // 이 리스너에만
        void on(String v) {}
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String common = "--spring.kafka.properties.max.poll.records=100";
        String consumer = "--spring.kafka.consumer.max-poll-records=50";
        String typo = "--spring.kafka.consumer.max-pol-records=50";
        show("아무 데도 안 적음", Plain.class);
        show("spring.kafka.properties 에 100", Plain.class, common);
        show(" + spring.kafka.consumer 에 50", Plain.class, common, consumer);
        show(" + @KafkaListener(properties) 에 10", OnListener.class, common, consumer);
        show("이름을 틀림 (max-pol-records)", Plain.class, typo);
    }

    static void show(String what, Class<?> config, String... settings) throws Exception {
        Peek.seen = null;
        var all = new ArrayList<>(List.of("--topic=" + topic("wins", 1), "--spring.kafka.consumer.properties.interceptor.classes=" + Peek.class.getName()));
        all.addAll(List.of(settings));
        try (var app = new SpringApplicationBuilder(config).run(all.toArray(String[]::new))) {
            await(10, "소비자", () -> Peek.seen != null || app.isActive());
            say("%s %s", wide(what, 38), Objects.requireNonNullElse(Peek.seen, "설정 없음(기본값 500)"));
        }
    }
}
