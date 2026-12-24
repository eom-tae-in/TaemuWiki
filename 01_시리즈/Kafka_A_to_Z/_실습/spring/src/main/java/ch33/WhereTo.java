package ch33;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;

/** 보상만 실패한 R2를 어디로 다시 넣을까요? 원래 토픽에는 통계 그룹도 있어요. */
public class WhereTo {
    static final List<String> rewards = new CopyOnWriteArrayList<>(), stats = new CopyOnWriteArrayList<>();

    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = {"${topic}", "${topic}-rewards-replay"}, groupId = "rewards")
        void reward(ConsumerRecord<String, String> r) { rewards.add(r.value()); }
        @KafkaListener(topics = "${topic}", groupId = "stats")
        void count(ConsumerRecord<String, String> r) { stats.add(r.value()); }
    }

    public static void main(String[] args) throws Exception {
        for (String to : List.of("", "-rewards-replay")) {
            String topic = topic("where", 1); exact(topic + "-rewards-replay", 1); rewards.clear(); stats.clear();
            try (var app = new SpringApplicationBuilder(App.class).run("--topic=" + topic); var p = producer()) {
                for (String v : List.of("R1", "R2", "R3")) send(p, topic, 0, "A:" + v, v);
                await(20, "처음 세 건", () -> stats.size() == 3 && rewards.size() == 3);
                send(p, topic + to, 0, "A:R2", "R2");
                await(20, "다시 넣은 것", () -> rewards.size() == 4); Thread.sleep(1500);
                say("%s 보상 %s  통계 %s = 반납 %d건", wide(to.isEmpty() ? "원래 토픽으로" : "보상 전용 토픽으로", 20), rewards, stats, stats.size());
            }
        }
    }
}
