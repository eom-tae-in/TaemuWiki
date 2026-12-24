package ch34;

import static lab.Lab.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

/** 지어낸 전화번호가 든 레코드가 실패해서 DLT로 갔어요. 번호가 어디까지 퍼졌을까요? */
public class WhatLeaks {
    static final String PHONE = "010-0000-1234";     // 지어낸 번호예요
    static final Logger log = LoggerFactory.getLogger(WhatLeaks.class);

    @EnableAutoConfiguration
    static class Silent {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) { throw new IllegalArgumentException("처리 못 함: " + r.value()); }
        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) { return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafka), new FixedBackOff(0, 0)); }
    }

    @EnableAutoConfiguration
    static class Careless {
        // #region careless
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) {
            throw new IllegalArgumentException("처리 못 함: " + r.value());  // 값을 통째로
        }

        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
            var toDlt = new DeadLetterPublishingRecoverer(kafka);
            return new DefaultErrorHandler((r, e) -> {
                toDlt.accept(r, e);
                log.error("격리함 {}", r);          // 레코드의 toString에는 값이 들어 있어요
            }, new FixedBackOff(0, 0));
        }
        // #endregion
    }

    @EnableAutoConfiguration
    static class Careful {
        // #region careful
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) {
            throw new IllegalArgumentException("처리 못 함: 모르는 형식");
        }

        /** 원본을 찾아갈 수 있을 만큼만. 값도 키도 적지 않아요. */
        static String where(ConsumerRecord<?, ?> r) {
            return r.topic() + "-" + r.partition() + "@" + r.offset()
                    + " " + r.serializedValueSize() + "바이트";
        }

        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
            var toDlt = new DeadLetterPublishingRecoverer(kafka);
            toDlt.excludeHeader(DeadLetterPublishingRecoverer.HeaderNames
                    .HeadersToAdd.EX_STACKTRACE);
            return new DefaultErrorHandler((r, e) -> {
                toDlt.accept(r, e);
                log.error("격리함 {} 까닭 {}", where(r), e.getCause().getMessage());
            }, new FixedBackOff(0, 0));
        }
        // #endregion
    }

    public static void main(String[] args) throws Exception {
        var ways = new LinkedHashMap<String, Class<?>>();
        ways.put("아무것도 안 붙임", Silent.class); ways.put("레코드를 통째로 적음", Careless.class); ways.put("자리와 까닭만 적음", Careful.class);
        var logs = new ArrayList<String>();
        say("%s%s%s%s%s%s", wide("", 22), wide("로그", 14), wide("예외 메시지", 13), wide("스택 헤더", 11), wide("DLT 값", 11), "헤더 크기");
        for (var way : ways.entrySet()) {
            String topic = topic("phone", 1), group = group("leak"), text; exact(topic + "-dlt", 1);
            try (var app = new SpringApplicationBuilder(way.getValue()).run("--topic=" + topic, "--group=" + group); var kept = new Logs(); var p = producer()) {
                send(p, topic, 0, "A:R1", "E1,200," + PHONE);
                await(20, "격리", () -> Objects.equals(saved(group, topic, 0), 1L)); text = kept.text();
            }
            var dead = all(topic + "-dlt").get(0); logs.add(text.strip());
            say("%s%s%s%s%s%,d바이트", wide(way.getKey(), 22), wide(text.isBlank() ? "한 줄도 없음" : yes(text), 14), wide(yes(header(dead, "kafka_dlt-exception-message")), 13), wide(yes(header(dead, "kafka_dlt-exception-stacktrace")), 11), wide(yes(dead.value()), 11), Arrays.stream(dead.headers().toArray()).mapToInt(h -> h.key().length() + h.value().length).sum());
        }
        say("%n레코드를 통째로 적은 로그"); for (String part : wrap(logs.get(1))) say("  %s", part);
        say("자리와 까닭만 적은 로그"); for (String part : wrap(logs.get(2))) say("  %s", part);
    }
    static String header(ConsumerRecord<?, ?> r, String name) { var h = r.headers().lastHeader(name); return h == null ? "" : new String(h.value(), StandardCharsets.UTF_8); }
    static String yes(String text) { return text.isEmpty() ? "뺐음" : text.contains(PHONE) ? "번호 있음" : "없음"; }
    static List<String> wrap(String line) {
        var out = new ArrayList<String>(); var now = new StringBuilder();
        for (String word : line.substring(line.indexOf(" - ") + 3).split(" ")) { if (now.length() + word.length() > 66) { out.add(now.toString()); now.setLength(0); } now.append(now.isEmpty() ? "" : " ").append(word); }
        out.add(now.toString()); return out;
    }
}
