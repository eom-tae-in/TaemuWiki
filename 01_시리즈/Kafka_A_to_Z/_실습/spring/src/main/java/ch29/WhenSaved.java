package ch29;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;

/** 한 번의 poll로 온 네 건을 처리하는 동안, 저장된 위치가 언제 바뀌는지 봐요. */
public class WhenSaved {
    static String topic, group;
    static final List<Long> before = new CopyOnWriteArrayList<>();

    // #region listeners
    @EnableAutoConfiguration
    static class Auto {                                  // 컨테이너가 알아서 저장
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(String v) throws Exception { look(); }
    }

    @EnableAutoConfiguration
    static class Manual {                                // 내가 끝났다고 말해야 저장
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(String v, Acknowledgment ack) throws Exception {
            look();
            ack.acknowledge();
        }
    }
    // #endregion

    static void look() throws Exception { Long s = saved(group, topic, 0); before.add(s == null ? -1L : s); }

    public static void main(String[] args) throws Exception {
        say("%s 1건째  2건째  3건째  4건째  다 끝난 뒤", wide("", 20));
        row("record", Auto.class, "--spring.kafka.listener.ack-mode=record");
        row("batch (기본값)", Auto.class);
        row("manual", Manual.class, "--spring.kafka.listener.ack-mode=manual");
        row("manual_immediate", Manual.class, "--spring.kafka.listener.ack-mode=manual_immediate");
        row("자동 커밋 (0.1초)", Auto.class, "--spring.kafka.consumer.enable-auto-commit=true", "--spring.kafka.consumer.auto-commit-interval=100ms");
    }

    static void row(String name, Class<?> config, String... settings) throws Exception {
        topic = topic("saved", 1); group = group("saved"); before.clear();
        try (var p = producer()) { for (int i = 1; i <= 4; i++) send(p, topic, 0, "A:R" + i, "E" + i + ",200"); }
        var all = new ArrayList<>(List.of("--topic=" + topic, "--group=" + group)); all.addAll(List.of(settings));
        try (var app = new SpringApplicationBuilder(config).run(all.toArray(String[]::new))) {
            await(20, name, () -> Objects.equals(saved(group, topic, 0), 4L));
        }
        var line = new StringBuilder(wide(name, 21));
        for (long b : before) line.append(wide(b < 0 ? "없음" : b, 7));
        say("%s%d", line, saved(group, topic, 0));
    }
}
