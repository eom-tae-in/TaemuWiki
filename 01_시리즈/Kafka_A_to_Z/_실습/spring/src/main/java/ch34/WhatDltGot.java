package ch34;

import static lab.Lab.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.support.serializer.*;

/** 못 읽은 값의 원본이 격리 토픽에 그대로 들어갔을까요? 보내는 변환기를 셋으로 바꿔 봐요. */
public class WhatDltGot {
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, RideReturned> r) {}
        // #region handler
        @Bean DefaultErrorHandler errorHandler(ProducerFactory<Object, Object> kafka) {
            return new DefaultErrorHandler(
                    new DeadLetterPublishingRecoverer(new KafkaTemplate<>(kafka)));
        }
        // #endregion
    }
    static class ByType extends App {
        // #region bytype
        /** 바이트는 바이트 그대로, 객체는 JSON으로 */
        @Bean ProducerFactory<Object, Object> producers(
                org.springframework.boot.kafka.autoconfigure.KafkaProperties yml) {
            var values = new DelegatingByTypeSerializer(Map.of(
                    byte[].class, new ByteArraySerializer(),
                    RideReturned.class, new JacksonJsonSerializer<RideReturned>()));
            var keys = new DelegatingByTypeSerializer(Map.of(
                    byte[].class, new ByteArraySerializer(),
                    String.class, new StringSerializer()));
            return new DefaultKafkaProducerFactory<>(
                    yml.buildProducerProperties(), keys, values);
        }
        // #endregion
    }

    public static void main(String[] args) throws Exception {
        say("보낸 원본           %s%n", CannotRead.BROKEN);
        run("StringSerializer", App.class, StringSerializer.class);
        run("JSON 변환기", App.class, JacksonJsonSerializer.class);
        run("타입마다 다르게", ByType.class, StringSerializer.class);
    }

    static void run(String what, Class<?> config, Class<?> serializer) throws Exception {
        String topic = topic("got", 1), group = group("got"); exact(topic + "-dlt", 1);
        try (var p = producer()) { send(p, topic, 0, "A:R2", CannotRead.BROKEN); }
        try (var app = new SpringApplicationBuilder(config).properties("logging.level.root=off").run("--topic=" + topic, "--group=" + group,
                "--spring.kafka.producer.value-serializer=" + serializer.getName(),
                "--spring.kafka.consumer.value-deserializer=" + ErrorHandlingDeserializer.class.getName(),
                "--spring.kafka.consumer.properties.spring.deserializer.value.delegate.class=" + CannotRead.Counting.class.getName())) {
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
            while (System.nanoTime() < until && !Objects.equals(saved(group, topic, 0), 1L)) Thread.sleep(200);
            var dead = all(topic + "-dlt");
            say("%s %s", wide(what, 19), dead.isEmpty() ? "격리 0건, 저장된 위치 " + saved(group, topic, 0) + " (되풀이 중)" : dead.get(0).value());
            if (!dead.isEmpty()) say("%s 원본과 %s", wide("", 19), dead.get(0).value().equals(CannotRead.BROKEN) ? "같음" : "다름");
        }
    }
}
