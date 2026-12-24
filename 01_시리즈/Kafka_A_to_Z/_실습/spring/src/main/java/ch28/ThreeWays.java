package ch28;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;

/** 같은 일(세 건을 읽고 위치를 저장하기)을 세 겹에서 해 봐요. */
public class ThreeWays {
    static final List<String> seen = new CopyOnWriteArrayList<>();
    static void handle(ConsumerRecord<String, String> r) { seen.add(r.value() + " @" + Thread.currentThread().getName()); }

    public static void main(String[] args) throws Exception {
        String topic = topic("three-ways", 1);
        try (var p = producer()) { for (String v : List.of("E1,200", "E2,200", "E1,900")) send(p, topic, 0, "A:R1", v); }
        report("순수 자바", topic, "plain", () -> plain(topic, group("x")));
        report("컨테이너", topic, "container", () -> container(topic, group("y")));
        report("@KafkaListener", topic, "boot", () -> boot(topic, group("z")));
    }

    // #region plain
    /** 순수 자바: 스레드, poll, 커밋, 멈추기, 닫기를 모두 직접 적어요. */
    static String plain(String topic, String group) throws Exception {
        var consumer = consumer(group);                    // 자동 커밋은 껐어요
        var thread = new Thread(() -> {
            try (consumer) {
                consumer.subscribe(List.of(topic));
                while (true) {
                    var records = consumer.poll(Duration.ofSeconds(5));
                    for (var r : records) handle(r);
                    if (!records.isEmpty()) consumer.commitSync();
                }
            } catch (WakeupException stop) { /* 멈추라는 신호 */ }
        }, "my-loop");
        thread.start();
        await(20, "세 건", () -> Objects.equals(saved(group, topic, 0), 3L));
        consumer.wakeup();
        thread.join();
        return group;
    }
    // #endregion

    // #region container
    /** 컨테이너: 반복문이 사라지고, 한 건을 처리하는 함수만 남아요. */
    static String container(String topic, String group) throws Exception {
        var consumers = new DefaultKafkaConsumerFactory<String, String>(Map.of(
                "bootstrap.servers", BS, "group.id", group,
                "auto.offset.reset", "earliest",
                "key.deserializer", StringDeserializer.class,
                "value.deserializer", StringDeserializer.class));
        var box = new ContainerProperties(topic);
        box.setMessageListener((MessageListener<String, String>) ThreeWays::handle);
        var container = new KafkaMessageListenerContainer<>(consumers, box);
        container.start();
        await(20, "세 건", () -> Objects.equals(saved(group, topic, 0), 3L));
        container.stop();
        return group;
    }
    // #endregion

    // #region boot
    /** Boot: 팩토리와 컨테이너를 만드는 코드도 사라져요. */
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void onReturn(ConsumerRecord<String, String> r) { handle(r); }
    }
    static String boot(String topic, String group) throws Exception {
        try (var app = new SpringApplicationBuilder(App.class)
                .run("--topic=" + topic, "--group=" + group)) {
            await(20, "세 건", () -> Objects.equals(saved(group, topic, 0), 3L));
        }
        return group;
    }
    // #endregion

    static void report(String name, String topic, String region, Callable<String> way) throws Exception {
        seen.clear(); String group = way.call();
        var source = java.nio.file.Files.readString(java.nio.file.Path.of("spring/src/main/java/ch28/ThreeWays.java"));
        long lines = source.split("// #region " + region + "\n")[1].split("// #endregion")[0].lines().filter(l -> !l.isBlank() && !l.strip().startsWith("/**")).count();
        say("%s (코드 %d줄)", name, lines);
        say("  처리 %s", seen.stream().map(s -> s.split(" @")[0]).toList());
        say("  스레드 %s%n  저장한 위치 %d", seen.get(0).split(" @")[1], saved(group, topic, 0));
    }
}
