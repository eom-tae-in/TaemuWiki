package ch29;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;

/** 세 번째 일이 먼저 끝나서 ack도 먼저 불러요. asyncAcks가 있고 없고의 차이를 봐요. */
public class OutOfOrderAck {
    static final Map<String, Acknowledgment> held = new ConcurrentHashMap<>();
    static final List<String> later = new CopyOnWriteArrayList<>();

    // #region listener
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(String value, Acknowledgment ack) {
            later.add(value);
            held.put(value, ack);              // 일은 다른 곳에서 하고, 나중에 ack해요
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        for (String async : List.of("false", "true")) {
            String topic = topic("ooo", 1), group = group("ooo"); held.clear(); later.clear();
            try (var p = producer()) { for (int i = 1; i <= 3; i++) send(p, topic, 0, "A:R" + i, "E" + i); }
            say("[async-acks=%s]", async);
            try (var app = new SpringApplicationBuilder(App.class).run("--topic=" + topic, "--group=" + group,
                    "--spring.kafka.listener.ack-mode=manual", "--spring.kafka.listener.async-acks=" + async, "--spring.kafka.listener.poll-timeout=200ms")) {
                await(20, "세 건", () -> held.size() == 3);
                // #region order
                for (String done : List.of("E3", "E2", "E1")) {        // 끝난 순서
                    held.get(done).acknowledge();
                    Thread.sleep(1000);
                    say("  %s 끝남 → 저장된 위치 %s", done, saved(group, topic, 0));
                    // #endregion
                    if (done.equals("E3")) {
                        try (var p = producer()) { send(p, topic, 0, "A:R4", "E4"); }
                        Thread.sleep(1000);
                        say("     그 사이 온 E4를 %s", later.contains("E4") ? "받음" : "아직 안 받음(일부러 쉬는 중)");
                    }
                }
                Thread.sleep(1000);
                say("  모두 끝난 뒤 받은 것 %s", later);
            }
        }
    }
}
