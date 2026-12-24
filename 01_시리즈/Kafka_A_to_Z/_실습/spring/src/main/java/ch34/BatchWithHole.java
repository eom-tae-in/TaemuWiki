package ch34;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.commons.logging.LogFactory;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.core.log.LogAccessor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.support.KafkaUtils;
import org.springframework.kafka.support.serializer.*;
import org.springframework.util.backoff.FixedBackOff;

/** 묶음으로 받으면 못 읽은 것이 빈자리(null)로 섞여 들어와요. */
public class BatchWithHole {
    static final List<String> calls = new CopyOnWriteArrayList<>(), saved = new CopyOnWriteArrayList<>();
    static final LogAccessor LOG = new LogAccessor(LogFactory.getLog(BatchWithHole.class));

    @EnableAutoConfiguration
    static class Naive extends WhatDltGot.ByType {
        @Override void on(ConsumerRecord<String, RideReturned> r) {}
        // #region naive
        @KafkaListener(topics = "${batch}", groupId = "${group}-b", batch = "true")
        void all(List<ConsumerRecord<String, RideReturned>> records) {
            note(records);
            var ids = records.stream().map(r -> r.value().eventId()).toList();
            saved.addAll(ids);                                     // 한 번에 저장
        }
        // #endregion
        @Override @Bean DefaultErrorHandler errorHandler(ProducerFactory<Object, Object> kafka) { return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(new KafkaTemplate<>(kafka)), new FixedBackOff(0, 2)); }
    }
    @EnableAutoConfiguration
    static class Checks extends WhatDltGot.ByType {
        @Override void on(ConsumerRecord<String, RideReturned> r) {}
        // #region checks
        @KafkaListener(topics = "${batch}", groupId = "${group}-b", batch = "true")
        void all(List<ConsumerRecord<String, RideReturned>> records) {
            note(records);
            for (int i = 0; i < records.size(); i++) {
                var broken = SerializationUtils.getExceptionFromHeader(records.get(i),
                        KafkaUtils.VALUE_DESERIALIZER_EXCEPTION_HEADER, LOG);
                if (broken != null)            // 어느 것인지 알려 줘요
                    throw new BatchListenerFailedException("못 읽음", broken, i);
                saved.add(records.get(i).value().eventId());
            }
        }
        // #endregion
        @Override @Bean DefaultErrorHandler errorHandler(ProducerFactory<Object, Object> kafka) { return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(new KafkaTemplate<>(kafka)), new FixedBackOff(0, 2)); }
    }
    static void note(List<ConsumerRecord<String, RideReturned>> records) { calls.add(records.stream().map(r -> r.value() == null ? "(빈자리)" : r.value().eventId()).toList().toString()); }

    public static void main(String[] args) throws Exception {
        for (Class<?> way : List.of(Naive.class, Checks.class)) {
            String topic = topic("hole", 1), group = group("hole"), other = topic("none", 1); exact(topic + "-dlt", 1); calls.clear(); saved.clear();
            try (var p = producer()) { send(p, topic, 0, "A:R1", CannotRead.good("E1", "R1")); send(p, topic, 0, "A:R2", CannotRead.BROKEN); send(p, topic, 0, "A:R3", CannotRead.good("E3", "R3")); }
            try (var app = new SpringApplicationBuilder(way).properties("logging.level.root=off").run("--topic=" + other, "--batch=" + topic, "--group=" + group,
                    "--spring.kafka.consumer.value-deserializer=" + ErrorHandlingDeserializer.class.getName(),
                    "--spring.kafka.consumer.properties.spring.deserializer.value.delegate.class=" + CannotRead.Counting.class.getName())) {
                await(20, "끝까지", () -> Objects.equals(lab.Lab.saved(group + "-b", topic, 0), 3L));
                say("[%s]", way == Naive.class ? "빈자리를 모르고 바로 씀" : "헤더를 보고 어느 것인지 알림");
                for (int i = 0; i < calls.size(); i++) say("  %d번째 호출 %s", i + 1, calls.get(i));
                say("  저장한 것 %s, 격리 %d건%n", saved, end(topic + "-dlt", 0));
            }
        }
    }
}
