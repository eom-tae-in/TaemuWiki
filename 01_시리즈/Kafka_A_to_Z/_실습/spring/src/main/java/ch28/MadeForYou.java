package ch28;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.*;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;

/** 내가 만들지 않았는데 생긴 빈과, 실제로 쓰이는 설정을 봐요. */
public class MadeForYou {
    // #region app
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(id = "rewards", topics = "${topic}")
        void onReturn(String value) {}
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String topic = topic("made", 3);
        say("[자동으로 생긴 빈]");
        try (var app = start(topic)) {
            for (Class<?> type : List.of(ProducerFactory.class, KafkaTemplate.class, ConsumerFactory.class,
                    ConcurrentKafkaListenerContainerFactory.class, KafkaAdmin.class, KafkaListenerEndpointRegistry.class))
                for (String name : app.getBeanNamesForType(type)) say("  %s %s", wide(shorten(name), 38), app.getBean(name).getClass().getSimpleName());
        }
        say("");
        say("%s%s%s", wide("[실제로 쓰이는 값]", 26), wide("안 정함", 12), "yml에 정함");
        Map<String, String> none, mine;
        try (var app = start(topic)) { none = effective(app); }
        // #region mine
        try (var app = start(topic,
                "--spring.kafka.listener.ack-mode=record",
                "--spring.kafka.listener.concurrency=3",
                "--spring.kafka.consumer.max-poll-records=100",
                "--spring.kafka.consumer.group-id=moduta",
                "--spring.kafka.producer.acks=1",
                "--spring.kafka.producer.properties.linger.ms=20")) {
        // #endregion
            mine = effective(app);
        }
        for (String k : none.keySet()) say("  %s%s%s", wide(k, 24), wide(none.get(k), 12), none.get(k).equals(mine.get(k)) ? "" : mine.get(k));
    }

    static String shorten(String name) { return name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : name; }

    static ConfigurableApplicationContext start(String topic, String... args) {
        var all = new ArrayList<>(List.of("--topic=" + topic)); all.addAll(List.of(args));
        return new SpringApplicationBuilder(App.class).run(all.toArray(String[]::new));
    }

    // #region effective
    /** 이름표만 보지 않고, 실제 컨테이너와 클라이언트에서 값을 꺼내요. */
    static Map<String, String> effective(ConfigurableApplicationContext app) {
        var container = (ConcurrentMessageListenerContainer<?, ?>)
                app.getBean(KafkaListenerEndpointRegistry.class)
                   .getListenerContainer("rewards");
        var props = container.getContainerProperties();
        var consumer = new ConsumerConfig(settings(
                app.getBean(ConsumerFactory.class).getConfigurationProperties()));
        var producer = new ProducerConfig(settings(
                app.getBean(ProducerFactory.class).getConfigurationProperties()));
        // #endregion
        var out = new LinkedHashMap<String, String>();
        out.put("그룹", container.getGroupId());
        out.put("ack-mode", props.getAckMode().toString());
        out.put("concurrency", container.getConcurrency() + "");
        out.put("poll 한 번의 최대 대기", props.getPollTimeout() + "ms");
        out.put("토픽이 없으면 멈춤", props.isMissingTopicsFatal() + "");
        out.put("max.poll.records", consumer.getInt("max.poll.records") + "");
        out.put("max.poll.interval.ms", consumer.getInt("max.poll.interval.ms") + "");
        out.put("acks", producer.getString("acks"));
        out.put("enable.idempotence", producer.getBoolean("enable.idempotence") + "");
        out.put("linger.ms", producer.getLong("linger.ms") + "");
        return out;
    }
    static Map<String, Object> settings(Map<String, Object> m) { return new HashMap<>(m); }
}
