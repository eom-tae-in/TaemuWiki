package ch29;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.BatchListenerFailedException;

/** 묶음 리스너에서 가운데 하나가 실패하면 어디부터 다시 올까요? */
public class WholeBatch {
    static final List<String> calls = new CopyOnWriteArrayList<>();
    static volatile String how; static String topic, group;

    @EnableAutoConfiguration
    static class App {
        // #region listener
        @KafkaListener(topics = "${topic}", groupId = "${group}", batch = "true")
        void on(List<ConsumerRecord<String, String>> records) throws Exception {
            calls.add(records.stream().map(r -> r.value()).toList()
                    + ", 저장된 위치 " + saved(group, topic, 0));
            for (var r : records)
                try { work(r); }
                catch (IllegalStateException e) {
                    if (how.equals("그냥 던짐")) throw e;
                    throw new BatchListenerFailedException("실패", e, r);   // 어느 것인지 알려요
                }
        }
        // #endregion
    }
    static void work(ConsumerRecord<String, String> r) { if (r.value().equals("E3") && calls.size() == 1) throw new IllegalStateException("처음 한 번만"); }

    public static void main(String[] args) throws Exception {
        for (String way : List.of("그냥 던짐", "어느 것인지 알려 줌")) {
            how = way; topic = topic("batch", 1); group = group("batch"); calls.clear();
            try (var p = producer()) { for (int i = 1; i <= 5; i++) send(p, topic, 0, "A:R" + i, "E" + i); }
            try (var app = new SpringApplicationBuilder(App.class).run("--topic=" + topic, "--group=" + group)) {
                await(30, "끝", () -> Objects.equals(saved(group, topic, 0), 5L));
            }
            say("[%s]", way);
            for (int i = 0; i < calls.size(); i++) say("  %d번째 호출 %s", i + 1, calls.get(i));
        }
    }
}
