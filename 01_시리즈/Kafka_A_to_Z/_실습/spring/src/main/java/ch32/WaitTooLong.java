package ch32;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.listener.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.util.backoff.FixedBackOff;

/** 한 번 쉬는 시간이 max.poll.interval.ms(여기서는 6초)보다 길면 그룹에서 쫓겨나요. */
public class WaitTooLong {
    static final List<String> events = new CopyOnWriteArrayList<>();
    static volatile long start;
    static void note(String what) { events.add(String.format("%4.0f초 %s", (System.nanoTime() - start) / 1e9, what)); }

    @EnableAutoConfiguration
    static class App {
        @KafkaListener(id = "long", topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) { note(r.value() + " 받음 (" + Thread.currentThread().getName().replaceAll(".*(\\d)-C.*", "소비자 $1") + ")"); if (r.value().equals("R1") && !System.getProperty("ok", "").equals("yes")) throw new IllegalStateException("아직 안 돼요"); }
        @Bean ConsumerAwareRebalanceListener watch() {
            return new ConsumerAwareRebalanceListener() {
                @Override public void onPartitionsLost(Consumer<?, ?> c, Collection<TopicPartition> p) { note("그룹에서 쫓겨남 (" + Thread.currentThread().getName().replaceAll(".*(\\d)-C.*", "소비자 $1") + ")"); }
            };
        }
    }
    static class Short extends App {
        @Bean DefaultErrorHandler errorHandler() { return new DefaultErrorHandler(new FixedBackOff(3000, 4)); }
    }
    // #region long
    static class Long10 extends App {
        @Bean DefaultErrorHandler errorHandler() {
            return new DefaultErrorHandler(new FixedBackOff(10_000, 1));     // 10초 쉬고 한 번 더
        }
    }
    // #endregion
    // #region pausing
    static class Pausing extends App {
        @Bean ThreadPoolTaskScheduler taskScheduler() { return new ThreadPoolTaskScheduler(); }
        @Bean DefaultErrorHandler errorHandler(KafkaListenerEndpointRegistry containers,
                ThreadPoolTaskScheduler clock) {
            // 자지 않고 "잠시 멈춤"을 걸어요. poll은 계속 부르니 쫓겨나지 않아요
            var pause = new ContainerPausingBackOffHandler(
                    new ListenerContainerPauseService(containers, clock));
            return new DefaultErrorHandler(null, new FixedBackOff(10_000, 1), pause);
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        run("3초씩 네 번 쉼: 합은 12초지만 한 번은 3초", Short.class);
        run("10초를 한 번에 쉼: 자면서 기다리기", Long10.class);
        run("같은 설정, 소비자 둘", Long10.class, "--spring.kafka.listener.concurrency=2");
        run("10초를 한 번에 쉼: 멈춤을 걸고 기다리기", Pausing.class);
    }

    static void run(String what, Class<?> config, String... more) throws Exception {
        String topic = topic("long", 1), group = group("long"); events.clear();
        try (var app = new SpringApplicationBuilder(config).run(java.util.stream.Stream.concat(java.util.stream.Stream.of(more), java.util.stream.Stream.of("--topic=" + topic, "--group=" + group, "--spring.kafka.consumer.properties.max.poll.interval.ms=6000")).toArray(String[]::new)); var p = producer()) {
            await(20, "맡음", () -> Objects.equals(PoisonPill.assigned(group), 1));
            start = System.nanoTime();
            for (String v : List.of("R1", "R2")) send(p, topic, 0, "A:" + v, v);
            long until = System.nanoTime() + 32_000_000_000L;
            while (System.nanoTime() < until && !Objects.equals(saved(group, topic, 0), 2L)) Thread.sleep(200);
            say("[%s]", what); events.forEach(e -> say("  %s", e));
            say("  저장된 위치 %s%n", saved(group, topic, 0));
        }
    }
}
