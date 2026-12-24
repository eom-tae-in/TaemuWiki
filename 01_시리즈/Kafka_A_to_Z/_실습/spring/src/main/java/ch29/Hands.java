package ch29;

import static lab.Lab.*;

import java.util.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.*;

/** concurrency=3일 때 스레드 셋이 파티션을 어떻게 나눠 갖는지 봐요. */
public class Hands {
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(id = "hands", topics = "#{'${topics}'.split(',')}", concurrency = "3") void on(String v) {}
    }

    public static void main(String[] args) throws Exception {
        String six = topic("six", 6), two = topic("two", 2), a = topic("a", 1), b = topic("b", 1), c = topic("c", 1);
        show("토픽 하나, 파티션 6개", six);
        show("토픽 하나, 파티션 2개", two);
        show("토픽 셋, 파티션 1개씩", a + "," + b + "," + c);
        show("토픽 셋, 파티션 1개씩 + RoundRobinAssignor", a + "," + b + "," + c,
                "--spring.kafka.consumer.properties.partition.assignment.strategy=org.apache.kafka.clients.consumer.RoundRobinAssignor");
    }

    static void show(String what, String topics, String... settings) throws Exception {
        long want = Arrays.stream(topics.split(",")).mapToLong(t -> t.contains("six") ? 6 : t.contains("two") ? 2 : 1).sum();
        var all = new ArrayList<>(List.of("--topics=" + topics, "--spring.kafka.listener.poll-timeout=200ms")); all.addAll(List.of(settings));
        try (var app = new SpringApplicationBuilder(App.class).run(all.toArray(String[]::new))) {
            var container = (ConcurrentMessageListenerContainer<?, ?>) app.getBean(KafkaListenerEndpointRegistry.class).getListenerContainer("hands");
            await(20, "나눠 갖기", () -> container.getContainers().stream().mapToInt(k -> k.getAssignedPartitions().size()).sum() == want);
            Thread.sleep(1500);                  // 셋이 모두 들어온 뒤의 모습을 봐요
            say("[%s]", what);
            for (var k : container.getContainers())
                say("  %s-C-1   %s", k.getListenerId(), k.getAssignedPartitions().isEmpty() ? "없음(놀고 있음)" : k.getAssignedPartitions().stream().map(p -> p.topic().replaceAll("lab06-(\\w+)-.*", "$1") + "-" + p.partition()).sorted().toList());
        }
    }
}
