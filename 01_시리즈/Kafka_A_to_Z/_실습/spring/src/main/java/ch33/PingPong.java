package ch33;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

/** 격리된 것을 저절로 다시 넣는 리스너를 만들었어요. 원인은 그대로예요. */
public class PingPong {
    static final AtomicInteger calls = new AtomicInteger(); static volatile int limit;

    @EnableAutoConfiguration
    static class App {
        final KafkaTemplate<String, String> kafka; final String topic;
        App(KafkaTemplate<String, String> kafka, @Value("${topic}") String topic) { this.kafka = kafka; this.topic = topic; }

        @KafkaListener(topics = "${topic}", groupId = "rewards")
        void on(ConsumerRecord<String, String> r) { calls.incrementAndGet(); throw new IllegalStateException("C 지역의 규칙이 없어요"); }

        // #region auto
        @KafkaListener(topics = "${topic}-dlt", groupId = "auto-replay")
        void again(ConsumerRecord<String, String> dead) {
            int times = times(dead);
            if (times >= limit) return;                    // 한도를 넘으면 사람에게 남겨요
            var again = new ProducerRecord<>(topic, dead.key(), dead.value());
            again.headers().add("x-replays", new byte[] {(byte) (times + 1)});
            kafka.send(again);
        }
        // #endregion
        static int times(ConsumerRecord<?, ?> r) { var h = r.headers().lastHeader("x-replays"); return h == null ? 0 : h.value()[0]; }
        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) { return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafka), new FixedBackOff(0, 0)); }
    }

    public static void main(String[] args) throws Exception {
        for (int max : new int[] {Integer.MAX_VALUE, 3}) {
            limit = max; calls.set(0); String topic = topic("pingpong", 1); exact(topic + "-dlt", 1);
            try (var app = new SpringApplicationBuilder(App.class).properties("logging.level.root=off").run("--topic=" + topic); var p = producer()) {
                await(20, "맡음", () -> Objects.equals(assigned("rewards"), 1) && Objects.equals(assigned("auto-replay"), 1));
                send(p, topic, 0, "C:R7", "E7,200"); Thread.sleep(10_000);
                say("%s 10초 동안 부른 횟수 %d번, 격리 토픽 %d줄", wide(max == 3 ? "세 번까지만" : "한도 없이", 13), calls.get(), end(topic + "-dlt", 0));
            }
        }
    }
    static Integer assigned(String group) throws Exception {
        try (var admin = admin()) { return admin.describeConsumerGroups(List.of(group)).describedGroups().get(group).get().members().stream().mapToInt(m -> m.assignment().topicPartitions().size()).sum(); }
    }
}
