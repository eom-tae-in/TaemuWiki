package ch33;

import static lab.Lab.*;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import lab.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

/** E05: 같은 사건 ID에 다른 금액이 왔어요. 다시 해도 소용없으니 격리 토픽으로 옮겨요. */
public class IntoDlt {
    static final List<String> calls = new CopyOnWriteArrayList<>();
    static volatile Pg pg;

    // #region app
    static class Conflict extends RuntimeException {
        Conflict(String why) { super(why); }
    }

    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "rewards")
        void on(ConsumerRecord<String, String> r) throws Exception {
            calls.add(r.value());
            if (Rewards.apply(pg, Rewards.Event.of(r)).equals("CONFLICT"))
                throw new Conflict("같은 사건 ID, 다른 내용");
        }

        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
            var handler = new DefaultErrorHandler(
                    new DeadLetterPublishingRecoverer(kafka),   // <토픽>-dlt로 보내요
                    new FixedBackOff(1000, 2));
            handler.addNotRetryableExceptions(Conflict.class);  // 이것은 바로 격리
            return handler;
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String topic = topic("into", 3); exact(topic + "-dlt", 1, "retention.ms=" + TimeUnit.DAYS.toMillis(30));
        try (var db = new Pg("into", "rewards")) {
            pg = db;
            try (var app = new SpringApplicationBuilder(App.class).properties("logging.level.root=off").run("--topic=" + topic); var p = producer()) {
                for (String v : List.of("E1,200", "E2,200", "E1,900", "E4,200")) send(p, topic, 2, v.startsWith("E4") ? "A:R4" : "A:R1", v);
                await(20, "네 건을 지나감", () -> Objects.equals(saved("rewards", topic, 2), 4L));
            }
            say("리스너가 받은 것   %s", calls);
            say("지급 원장          %s, 저장된 위치 %d", db.rows("SELECT ride_id, points FROM payout ORDER BY ride_id"), saved("rewards", topic, 2));
            var dead = all(topic + "-dlt");
            say("격리 토픽          %d건%n", dead.size());
            for (var r : dead) {
                say("%d번 파티션, 키 %s, 값 %s", r.partition(), r.key(), r.value());
                for (var h : r.headers()) say("  %s %6d바이트  %s", wide(h.key(), 34), h.value().length, show(h.key(), h.value()));
            }
        }
    }

    static String show(String name, byte[] v) {
        if (name.endsWith("offset") || name.endsWith("timestamp")) return name.endsWith("timestamp") ? "(시각)" : ByteBuffer.wrap(v).getLong() + "";
        if (name.endsWith("partition")) return ByteBuffer.wrap(v).getInt() + "";
        String s = new String(v, StandardCharsets.UTF_8).lines().findFirst().orElse("").replaceAll("lab06-into-\\w+", "lab06-into");
        return s.length() > 26 ? s.substring(0, 26) + "..." : s;
    }
}
