package ch34;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.support.serializer.*;

/** 멀쩡한 JSON인데 못 읽어요. 보내는 쪽이 자기 클래스 이름을 헤더에 넣었거든요. */
public class WrongType {
    static final String THEIRS = "com.moduta.rental.ReturnMessage";      // 보내는 팀의 프로젝트에만 있는 클래스
    static volatile String result;

    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, Object> r) { result = "받음 " + r.value().getClass().getSimpleName(); }
        @Bean DefaultErrorHandler errorHandler() {
            return new DefaultErrorHandler((r, e) -> { Throwable c = e; while (c.getCause() != null) c = c.getCause(); result = "못 읽음: " + String.valueOf(c.getMessage()).lines().findFirst().orElse(""); });
        }
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("type", 1);
        try (var p = producer()) {                              // JacksonJsonSerializer가 붙이는 것과 같은 헤더
            var r = new org.apache.kafka.clients.producer.ProducerRecord<>(topic, "A:R1", "{\"eventId\":\"E1\",\"tenantId\":\"A\",\"rideId\":\"R1\",\"bikeId\":\"B17\"}");
            r.headers().add("__TypeId__", THEIRS.getBytes()); p.send(r).get();
        }
        var r = all(topic).get(0);
        say("값      %s", r.value());
        for (var h : r.headers()) say("헤더  %s = %s%n", h.key(), new String(h.value()));

        String mine = RideReturned.class.getName(), json = "--spring.kafka.consumer.properties.spring.json.";
        read(topic, "아무 설정도 없음");
        read(topic, "모든 패키지를 믿음", json + "trusted.packages=*");
        read(topic, "내 타입을 기본으로 적음", json + "value.default.type=" + mine);
        read(topic, "헤더를 안 보고 내 타입으로", json + "use.type.headers=false", json + "value.default.type=" + mine);
    }

    static void read(String topic, String what, String... settings) throws Exception {
        String group = group("type"); result = null;
        var all = new ArrayList<>(List.of("--topic=" + topic, "--group=" + group, "--spring.kafka.consumer.value-deserializer=" + ErrorHandlingDeserializer.class.getName(),
                "--spring.kafka.consumer.properties.spring.deserializer.value.delegate.class=" + JacksonJsonDeserializer.class.getName())); all.addAll(List.of(settings));
        try (var app = new SpringApplicationBuilder(App.class).properties("logging.level.root=off").run(all.toArray(String[]::new))) {
            await(20, "결과", () -> result != null);
            say("%s", what); say("    %s", result.length() > 68 ? result.substring(0, 68) + "..." : result);
        }
    }
}
