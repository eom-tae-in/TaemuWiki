package ch34;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Headers;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.serializer.*;

/** 가운데 한 건이 잘린 JSON이에요. 리스너는 몇 번 불릴까요? */
public class CannotRead {
    static final List<String> got = new CopyOnWriteArrayList<>();
    static final AtomicInteger tried = new AtomicInteger();

    static final String BROKEN = "{\"eventId\":\"E2\",\"tenantId\":\"A\",\"ri";
    static String good(String event, String ride) { return "{\"eventId\":\"" + event + "\",\"tenantId\":\"A\",\"rideId\":\"" + ride + "\",\"bikeId\":\"B17\",\"bikeVersion\":9}"; }

    /** 몇 번 풀어 보려 했는지 세요. */
    public static class Counting extends JacksonJsonDeserializer<RideReturned> {
        public Counting() { super(RideReturned.class, false); }
        @Override public RideReturned deserialize(String topic, Headers h, byte[] data) { if (data != null && data.length == BROKEN.length()) tried.incrementAndGet(); return super.deserialize(topic, h, data); }
    }

    // #region listener
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, RideReturned> r) {
            got.add(r.value().eventId());
        }
    }
    // #endregion

    // #region settings
    static final Map<String, String[]> WAYS = new LinkedHashMap<>();
    static {
        String consumer = "--spring.kafka.consumer.",
               json = Counting.class.getName(),            // JSON을 풀면서 횟수를 세요
               wrap = ErrorHandlingDeserializer.class.getName();
        WAYS.put("JSON 변환기만", new String[] {
            consumer + "value-deserializer=" + json});
        WAYS.put("ErrorHandlingDeserializer로 감쌈", new String[] {
            consumer + "value-deserializer=" + wrap,
            consumer + "properties.spring.deserializer.value.delegate.class="
                     + json});
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        for (var way : WAYS.entrySet()) {
            String topic = topic("cannot", 1), group = group("cannot"); got.clear(); tried.set(0);
            var settings = new ArrayList<>(List.of("--topic=" + topic, "--group=" + group)); settings.addAll(List.of(way.getValue()));
            try (var p = producer()) { send(p, topic, 0, "A:R1", good("E1", "R1")); send(p, topic, 0, "A:R2", BROKEN); send(p, topic, 0, "A:R3", good("E3", "R3")); }
            try (var app = new SpringApplicationBuilder(App.class).properties("logging.level.root=off").run(settings.toArray(String[]::new))) {
                await(20, "첫 건", () -> !got.isEmpty()); long size;
                try (var logs = new Logs()) { tried.updateAndGet(n -> Math.min(n, 1)); Thread.sleep(5000); size = logs.bytes.size(); }
                say("[%s]", way.getKey());
                say("  5초 동안 깨진 것을 풀어 본 횟수 %s, 쌓인 로그 %s", many(tried.get()), size > 1_000_000 ? size / 1_000_000 + "MB" : size / 1000 + "KB");
                say("  리스너가 받은 것 %s, 저장된 위치 %s%n", got, saved(group, topic, 0));
            }
        }
    }
    static String many(int n) { return n >= 10_000 ? n / 10_000 + "만 번 넘음" : n >= 1000 ? n / 1000 + "천 번 넘음" : n >= 100 ? n / 100 + "백 번 넘음" : n + "번"; }
}
