package ch32;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.event.ConsumerStoppedEvent;

/** 예외(Exception)와 달리 Error는 오류 처리기를 거치지 않아요. 컨테이너가 조용히 멈춰요. */
public class ThrewError {
    static final List<String> got = new CopyOnWriteArrayList<>();
    static volatile String stopped = "없음";

    @EnableAutoConfiguration
    static class App {
        @KafkaListener(id = "rewards", topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) {
            got.add(r.value());
            if (r.value().equals("R2")) throw new ExceptionInInitializerError("설정 파일이 없어요");
        }
        // #region event
        @EventListener void onStop(ConsumerStoppedEvent e) {   // 컨테이너가 멈추면 알려 줘요
            stopped = e.getReason().name();
        }
        // #endregion
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("error", 1), group = group("error");
        try (var app = new SpringApplicationBuilder(App.class).run("--topic=" + topic, "--group=" + group); var p = producer()) {
            for (String v : List.of("R1", "R2", "R3")) send(p, topic, 0, "A:" + v, v);
            await(20, "멈춤", () -> !stopped.equals("없음"));
            send(p, topic, 0, "A:R4", "R4"); Thread.sleep(3000);
            var c = app.getBean(KafkaListenerEndpointRegistry.class).getListenerContainer("rewards");
            say("앱은 켜져 있나요?        %s", app.isActive() ? "예" : "아니요");
            say("리스너는 돌고 있나요?    %s (멈춘 까닭: %s)", c.isRunning() ? "예" : "아니요", stopped);
            say("받은 것 %s, 저장된 위치 %s, 토픽의 끝 %d", got, saved(group, topic, 0), end(topic, 0));
        }
    }
}
