package ch29;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;

/** acknowledge()를 부르지 않은 레코드는 언제 다시 올까요? */
public class NotAcked {
    static final List<String> got = new CopyOnWriteArrayList<>();
    static volatile boolean allow;

    // #region listener
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(String value, Acknowledgment ack) {
            got.add(value);
            if (value.equals("E3") && !allow) return;    // 실패했으니 ack를 안 해요
            ack.acknowledge();
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String topic = topic("notacked", 1), group = group("notacked");
        try (var p = producer()) { for (int i = 1; i <= 3; i++) send(p, topic, 0, "A:R" + i, "E" + i); }
        try (var app = start(topic, group)) {
            await(20, "세 건", () -> got.size() == 3);
            Thread.sleep(3000);
            say("E3까지 받고 3초 기다림: 받은 것 %s, 저장된 위치 %d", got, saved(group, topic, 0));
        }
        got.clear();
        try (var app = start(topic, group)) {
            await(20, "다시", () -> got.size() == 1);
            say("앱을 다시 켬:           받은 것 %s, 저장된 위치 %d", got, saved(group, topic, 0));
            got.clear();
            try (var p = producer()) { send(p, topic, 0, "A:R4", "E4"); }
            await(20, "E4", () -> Objects.equals(saved(group, topic, 0), 4L));
            say("E4가 오고 ack함:        받은 것 %s, 저장된 위치 %d", got, saved(group, topic, 0));
        }
        got.clear(); allow = true;
        try (var app = start(topic, group)) {
            Thread.sleep(3000);
            say("한 번 더 다시 켬:       받은 것 %s", got);
        }
    }
    static org.springframework.context.ConfigurableApplicationContext start(String topic, String group) {
        return new SpringApplicationBuilder(App.class).run("--topic=" + topic, "--group=" + group, "--spring.kafka.listener.ack-mode=manual_immediate");
    }
}
