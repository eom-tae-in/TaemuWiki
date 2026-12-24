package ch32;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.*;

/** 같은 자전거의 상태 8이 재시도 토픽에서 쉬는 동안 9와 10이 먼저 처리돼요. */
public class Overtake {
    record Seen(int version, String state) {}
    static final Map<String, Seen> trusting = new ConcurrentHashMap<>(), checking = new ConcurrentHashMap<>();
    static final List<String> order = new CopyOnWriteArrayList<>();

    @EnableAutoConfiguration
    static class App {
        // #region listener
        @RetryableTopic(attempts = "3", backOff = @BackOff(delay = 1000))
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) {
            String[] v = r.value().split(",");
            var now = new Seen(Integer.parseInt(v[0]), v[1]);
            if (now.version == 8 && !order.contains("8 실패")) {
                order.add("8 실패");
                throw new IllegalStateException("지도 서버가 잠깐 응답을 안 해요");
            }
            order.add(now.version + " 처리");
            trusting.put(r.key(), now);                             // 온 대로 믿기
            checking.merge(r.key(), now,                            // 번호가 클 때만
                    (old, it) -> it.version > old.version ? it : old);
        }
        // #endregion
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("overtake", 1);
        try (var app = new SpringApplicationBuilder(App.class).run("--topic=" + topic, "--group=" + group("overtake")); var p = producer()) {
            Thread.sleep(3000);
            for (String v : List.of("8,확보", "9,반납", "10,대여 가능")) send(p, topic, 0, "A:B17", v);
            await(20, "네 번", () -> order.size() == 4);
            say("처리한 순서           %s", order);
            say("온 대로 믿은 지도     %s", show(trusting)); say("번호를 본 지도        %s", show(checking));
        }
    }
    static String show(Map<String, Seen> map) { var s = map.get("A:B17"); return s.version + "번 " + s.state; }
}
