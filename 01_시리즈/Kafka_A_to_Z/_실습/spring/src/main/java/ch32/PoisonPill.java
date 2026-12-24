package ch32;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** R2는 몇 번을 해도 실패해요. 뒤의 R3과 옆 파티션의 S1은 언제 처리될까요? */
public class PoisonPill {
    static final Map<String, List<Long>> calls = new ConcurrentHashMap<>();
    static final Map<String, Long> done = new ConcurrentHashMap<>();
    static volatile long start;
    static void called(String id) { calls.computeIfAbsent(id, v -> new CopyOnWriteArrayList<>()).add(now()); }
    static long now() { return (System.nanoTime() - start) / 1_000_000; }

    // #region listener
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(id = "poison", topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) {
            called(r.value());
            if (r.value().equals("R2"))
                throw new IllegalStateException("늘 실패해요");
            done.put(r.value(), now());
        }
    }
    // #endregion

    // #region twice
    static class TwoMore extends App {
        @Bean DefaultErrorHandler errorHandler() {
            return new DefaultErrorHandler(new FixedBackOff(1000, 2));  // 1초 쉬고 두 번 더
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        run("아무 설정도 안 함", App.class, 1);
        run("1초 쉬고 두 번 더", TwoMore.class, 1);
        run("1초 쉬고 두 번 더, 스레드 둘", TwoMore.class, 2);
        run("1초마다 끝없이, 6초 동안", Forever.class, 1);
    }

    static class Forever extends App {
        @Bean DefaultErrorHandler errorHandler() { return new DefaultErrorHandler(new FixedBackOff(1000, FixedBackOff.UNLIMITED_ATTEMPTS)); }
    }

    static void run(String what, Class<?> config, int threads) throws Exception {
        String topic = topic("poison", 2), group = group("poison"); calls.clear(); done.clear();
        try (var app = new SpringApplicationBuilder(config).run("--topic=" + topic, "--group=" + group, "--spring.kafka.listener.concurrency=" + threads); var p = producer()) {
            await(20, "두 파티션을 나눠 맡음", () -> Objects.equals(assigned(group), 2) && busy(group) == threads); Thread.sleep(1000);
            start = System.nanoTime();
            for (String v : List.of("R1", "R2", "R3")) send(p, topic, 0, "A:" + v, v);
            Thread.sleep(300); start = System.nanoTime() - 300_000_000L;
            send(p, topic, 1, "A:S1", "S1");                                   // R2가 실패하는 동안 옆 파티션에 와요
            if (config == Forever.class) Thread.sleep(6000); else await(20, "R3과 S1", () -> done.containsKey("R3") && done.containsKey("S1") && Objects.equals(saved(group, topic, 0), 3L));
            say("[%s]", what);
            for (String v : List.of("R1", "R2", "R3", "S1")) {
                var c = calls.getOrDefault(v, List.of());
                say("  %s %s %s", v, wide(c.size() + "번 부름", 11), done.containsKey(v) ? String.format("%.1f초에 끝남", done.get(v) / 1000.0) : c.isEmpty() ? "한 번도 못 받음" : "끝내 실패");
            }
            say("  저장된 위치: 0번 파티션 %s / 1번 파티션 %s%n", saved(group, topic, 0), saved(group, topic, 1));
        }
    }

    /** 파티션을 하나라도 맡은 소비자의 수 */
    static long busy(String group) throws Exception {
        try (var admin = admin()) { return admin.describeConsumerGroups(List.of(group)).describedGroups().get(group).get(10, TimeUnit.SECONDS).members().stream().filter(m -> !m.assignment().topicPartitions().isEmpty()).count(); }
    }
    static Integer assigned(String group) throws Exception {
        try (var admin = admin()) {
            return admin.describeConsumerGroups(List.of(group)).describedGroups().get(group).get(10, TimeUnit.SECONDS).members().stream().mapToInt(m -> m.assignment().topicPartitions().size()).sum();
        }
    }
}
