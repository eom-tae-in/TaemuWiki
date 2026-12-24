package ch32;

import static lab.Lab.*;
import static org.springframework.kafka.retrytopic.TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import lab.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.kafka.annotation.*;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** E04: R2의 지급이 두 번 실패하고 세 번째에 돼요. 그 자리에서 기다리기와 다른 토픽에서 기다리기를 견줘요. */
public class ThirdTime {
    static final List<String> log = new CopyOnWriteArrayList<>();
    static volatile Pg pg; static volatile long start; static volatile int failures;

    // #region pay
    static void pay(ConsumerRecord<String, String> r) throws Exception {
        if (r.key().equals("A:R2") && failures < 2) {
            failures++;
            note(r, "실패");
            throw new TransientDataAccessResourceException("DB가 잠깐 바빠요");
        }
        note(r, Rewards.apply(pg, Rewards.Event.of(r)));
    }
    // #endregion

    static void note(ConsumerRecord<?, ?> r, String how) {
        long t = (System.nanoTime() - start) / 100_000_000;
        log.add(String.format("  %.1f초  %s %s  %s", t / 10.0, r.key(), wide(how, 8), shorten(r.topic())));
    }
    static String shorten(String topic) { return topic.contains("-retry") ? "재시도 토픽" + (topic.matches(".*retry-\\d+") ? topic.replaceAll(".*retry-(\\d+)", "($1)") : "") : "원래 토픽"; }

    // #region here
    @EnableAutoConfiguration
    static class WaitHere {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) throws Exception { pay(r); }

        @Bean DefaultErrorHandler errorHandler() {
            return new DefaultErrorHandler(new FixedBackOff(1000, 3));   // 1초씩, 세 번까지 더
        }
    }
    // #endregion

    // #region aside
    @EnableAutoConfiguration
    static class WaitAside {
        @RetryableTopic(attempts = "4",                    // 처음 한 번 + 세 번 더
                backOff = @BackOff(delay = 1000, multiplier = 2),
                topicSuffixingStrategy = SUFFIX_WITH_INDEX_VALUE)
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) throws Exception { pay(r); }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        run("그 자리에서 1초씩 기다리기", WaitHere.class);
        run("재시도 토픽으로 옮겨 1초, 2초 기다리기", WaitAside.class);
    }

    static void run(String what, Class<?> config) throws Exception {
        String topic = topic("third", 1), group = group("third"); log.clear(); failures = 0;
        try (var db = new Pg("third", "rewards")) {
            pg = db;
            try (var app = new SpringApplicationBuilder(config).run("--topic=" + topic, "--group=" + group); var p = producer()) {
                Thread.sleep(4000);                                            // 재시도 토픽의 리스너까지 자리를 잡게
                start = System.nanoTime();
                for (int i = 1; i <= 3; i++) send(p, topic, 0, "A:R" + i, "E" + i + ",200");
                await(30, "세 건 지급", () -> db.number("SELECT count(*) FROM payout") == 3);
                await(10, "위치 저장", () -> Objects.equals(saved(group, topic, 0), 3L));
                say("[%s]", what); log.forEach(System.out::println);
                say("  지급 %d건, 잔액 %d점, 저장된 위치 %d", db.number("SELECT count(*) FROM payout"), db.number("SELECT sum(points) FROM balance"), saved(group, topic, 0));
                try (var admin = admin()) {
                    var extra = admin.listTopics().names().get(10, TimeUnit.SECONDS).stream().filter(t -> t.startsWith(topic + "-")).map(t -> t.substring(topic.length())).sorted().collect(Collectors.joining(", "));
                    say("  스프링이 만든 토픽: %s%n", extra.isEmpty() ? "없음" : extra);
                }
            }
        }
    }
}
