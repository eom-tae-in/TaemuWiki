package ch33;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

/** E05: 격리 토픽이 없어서 격리하기도 실패해요. 원래 레코드는 어떻게 될까요? */
public class DltDown {
    static final AtomicInteger calls = new AtomicInteger();
    static final Set<String> done = ConcurrentHashMap.newKeySet();

    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) {
            if (r.value().equals("R2")) { calls.incrementAndGet(); throw new IllegalStateException("늘 실패해요"); }
            done.add(r.value());
        }
    }
    // #region both
    static class Checked extends App {
        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
            return new DefaultErrorHandler(
                    new DeadLetterPublishingRecoverer(kafka),   // 답을 확인해요(기본)
                    new FixedBackOff(200, 2));
        }
    }
    static class Unchecked extends App {
        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
            var toDlt = new DeadLetterPublishingRecoverer(kafka);
            toDlt.setFailIfSendResultIsError(false);            // 실패해도 넘어가요
            return new DefaultErrorHandler(toDlt, new FixedBackOff(200, 2));
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        for (var way : List.of(Checked.class, Unchecked.class)) {
            String topic = topic("down", 1), group = group("down"); calls.set(0); done.clear();
            try (var app = new SpringApplicationBuilder(way).properties("logging.level.root=off").run("--topic=" + topic, "--group=" + group,
                    "--spring.kafka.producer.properties.max.block.ms=2000"); var p = producer()) {
                for (String v : List.of("R1", "R2", "R3")) send(p, topic, 0, "A:" + v, v);
                Thread.sleep(12_000);
                say("[격리 보내기의 결과를 %s]", way == Checked.class ? "확인함(기본값)" : "확인하지 않음");
                say("  격리 토픽이 없는 12초 동안: R2를 부른 횟수 %d번, R3 %s, 저장된 위치 %d", calls.get(), done.contains("R3") ? "처리됨" : "기다리는 중", saved(group, topic, 0));
                exact(topic + "-dlt", 1);
                await(30, "R3까지", () -> Objects.equals(saved(group, topic, 0), 3L)); Thread.sleep(500);
                say("  격리 토픽을 만든 뒤: 격리된 것 %s, R3 %s, 저장된 위치 %d%n", all(topic + "-dlt").stream().map(ConsumerRecord::value).toList(), done.contains("R3") ? "처리됨" : "못 받음", saved(group, topic, 0));
            }
        }
    }
}
