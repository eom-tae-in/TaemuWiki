package ch31;

import static lab.Lab.await;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import lab.Ledger;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;
import org.apache.kafka.streams.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** 진짜 브로커에 붙는 시험. 어떤 브로커에 붙을지는 아래 세 클래스가 정해요. */
abstract class BrokerTest {
    abstract String bs();

    @BeforeEach void deploy() throws Exception {                   // 배포처럼 토픽을 만들어요
        try (var admin = Admin.create(Map.of("bootstrap.servers", bs()))) {
            var old = new HashSet<>(admin.listTopics().names().get());
            old.retainAll(Set.of("returns", "riders", "named", "granted"));
            admin.deleteTopics(old).all().get();
            for (int i = 0; i < 50 && admin.listTopics().names().get().stream().anyMatch(old::contains); i++) Thread.sleep(100);
            // #region ready
            admin.createTopics(Granting.topics()).all().get();
            var ends = new HashMap<TopicPartition, OffsetSpec>();
            for (var topic : Granting.topics())
                for (int i = 0; i < topic.numPartitions(); i++)
                    ends.put(new TopicPartition(topic.name(), i), OffsetSpec.latest());
            await(20, "파티션마다 리더의 답", () -> {
                try { admin.listOffsets(ends).all().get(); return true; }
                catch (ExecutionException notYet) { return false; }
            });
            // #endregion
        }
    }

    // #region round
    @Test void 보낸_점수를_그대로_읽는다() throws Exception {
        try (var p = new KafkaProducer<String, Number>(Map.of("bootstrap.servers", bs(), "max.block.ms", 5000,
                "key.serializer", StringSerializer.class, "value.serializer", Granting.writes()))) {
            p.send(Granting.grant("A:R1", 30)).get(10, TimeUnit.SECONDS);
        }
        try (var c = new KafkaConsumer<String, Integer>(Map.of("bootstrap.servers", bs(), "group.id", "g" + System.nanoTime(),
                "auto.offset.reset", "earliest", "key.deserializer", StringDeserializer.class, "value.deserializer", Granting.reads()))) {
            c.subscribe(List.of("granted"));
            assertEquals(200, first(c).value());
        }
    }
    // #endregion

    @Test void 스트림이_이름을_붙여_내보낸다(@TempDir Path state) throws Exception {
        var config = new Properties();
        config.putAll(Map.of("application.id", "join-" + System.nanoTime(), "bootstrap.servers", bs(), "default.key.serde", Serdes.StringSerde.class, "default.value.serde", Serdes.StringSerde.class,
                "auto.offset.reset", "earliest", "commit.interval.ms", 100, "state.dir", state.toString()));
        var broken = new CompletableFuture<Throwable>();
        try (var streams = new KafkaStreams(Granting.join(), config); var p = strings(); var c = reader("read-" + System.nanoTime())) {
            streams.setUncaughtExceptionHandler(e -> { broken.complete(e); return org.apache.kafka.streams.errors.StreamsUncaughtExceptionHandler.StreamThreadExceptionResponse.SHUTDOWN_CLIENT; });
            // #region now
            long now = System.currentTimeMillis();       // 1970년의 시각을 적으면 보관 기간이 지난 것으로 보고 지워요
            for (int i = 1; i <= 12; i++) {              // 손님 열두 명, 반납 열두 건
                p.send(new ProducerRecord<>("riders", null, now, "U" + i, "손님" + i));
                p.send(new ProducerRecord<>("returns", null, now + 1, "U" + i, "R" + i));
            }
            // #endregion
            p.flush(); streams.start();
            c.subscribe(List.of("named"));
            var got = new TreeSet<String>();
            long until = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (got.size() < 12 && System.nanoTime() < until && !broken.isDone()) for (var r : c.poll(Duration.ofMillis(200))) got.add(r.value());
            assertEquals(12, got.size(), "이름이 붙어 나온 반납");
        }
    }

    @Test void 지급하고_위치를_저장한다() throws Exception {
        try (var p = strings(); var ledger = new Ledger(true); var c = reader("pay-" + System.nanoTime())) {
            p.send(new ProducerRecord<>("returns", "A:R1", "E1")).get();
            c.subscribe(List.of("returns"));
            Granting.handle(c, first(c).key(), ledger);
            assertEquals(1, ledger.rows().size());
            assertEquals(1, c.committed(c.assignment()).values().stream().filter(Objects::nonNull).mapToLong(OffsetAndMetadata::offset).sum());
        }
    }

    KafkaProducer<String, String> strings() { return new KafkaProducer<>(Map.of("bootstrap.servers", bs()), new StringSerializer(), new StringSerializer()); }
    KafkaConsumer<String, String> reader(String group) { return new KafkaConsumer<>(Map.of("bootstrap.servers", bs(), "group.id", group, "auto.offset.reset", "earliest", "enable.auto.commit", false), new StringDeserializer(), new StringDeserializer()); }
    static <V> ConsumerRecord<String, V> first(KafkaConsumer<String, V> c) {
        long until = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < until) {
            for (var r : c.poll(Duration.ofMillis(200))) return r;
        }
        throw new AssertionError("30초 동안 아무것도 안 왔어요");
    }
}
