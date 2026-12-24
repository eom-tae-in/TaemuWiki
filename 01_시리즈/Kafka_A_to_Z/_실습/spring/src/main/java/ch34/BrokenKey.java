package ch34;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.LongDeserializer;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.support.serializer.*;

/** 값은 멀쩡한데 키를 못 읽어요. 받는 쪽은 키가 숫자(8바이트)라고 알고 있었어요. */
public class BrokenKey {
    static final List<String> got = Collections.synchronizedList(new ArrayList<>());

    @EnableAutoConfiguration
    static class App extends WhatDltGot.ByType {
        @Override void on(ConsumerRecord<String, RideReturned> r) {}
        @KafkaListener(topics = "${orders}", groupId = "${group}")
        void number(ConsumerRecord<Long, RideReturned> r) { got.add(r.value().eventId()); }
        @Override @Bean DefaultErrorHandler errorHandler(ProducerFactory<Object, Object> kafka) { return super.errorHandler(kafka); }
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("key", 1), none = topic("none", 1), group = group("key"); exact(topic + "-dlt", 1);
        try (var p = producer()) { send(p, topic, 0, "A:R1", CannotRead.good("E1", "R1")); send(p, topic, 0, "12345678", CannotRead.good("E2", "R2")); }
        // #region settings
        String both = ErrorHandlingDeserializer.class.getName(),
               inner = "--spring.kafka.consumer.properties.spring.deserializer.";
        String[] settings = {
            "--spring.kafka.consumer.key-deserializer=" + both,        // 키도 감싸요
            inner + "key.delegate.class=" + LongDeserializer.class.getName(),
            "--spring.kafka.consumer.value-deserializer=" + both,
            inner + "value.delegate.class=" + CannotRead.Counting.class.getName()};
        // #endregion
        var all = new ArrayList<>(List.of("--topic=" + none, "--orders=" + topic, "--group=" + group)); all.addAll(List.of(settings));
        try (var app = new SpringApplicationBuilder(App.class).properties("logging.level.root=off").run(all.toArray(String[]::new))) {
            await(20, "두 건", () -> Objects.equals(saved(group, topic, 0), 2L));
        }
        var dead = all(topic + "-dlt").get(0);
        say("리스너가 받은 것 %s, 저장된 위치 %d", got, saved(group, topic, 0));
        say("격리된 키 %s, 값은 원본과 %s", dead.key(), dead.value().equals(CannotRead.good("E1", "R1")) ? "같음" : "다름");
        for (var h : dead.headers()) if (h.key().contains("-key-") && !h.key().endsWith("stacktrace")) { var v = new String(h.value()); say("  %s = %s", h.key(), v.length() > 40 ? v.substring(0, 40) + "..." : v); }
    }
}
