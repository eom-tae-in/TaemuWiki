package moduta;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;

/** 실습용 토픽 하나. 만들고, 보내고, 처음부터 끝까지 세어 봐요. */
class Topic {
    static final String AT = System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost") + ":39092";
    final String name;
    Topic(String name) { this.name = name; }

    /** 시험마다 새 이름으로 빈 토픽을 만들어요. 컨테이너를 지우면 함께 사라져요. */
    static Topic fresh(String prefix, int partitions) throws Exception {
        var t = new Topic(prefix + "-" + UUID.randomUUID().toString().substring(0, 8));
        try (var admin = Admin.create(Map.of("bootstrap.servers", AT))) { admin.createTopics(List.of(new NewTopic(t.name, partitions, (short) 1))).all().get(); }
        return t;
    }
    static Producer<String, String> producer(Object... more) {
        var p = new HashMap<String, Object>(Map.of("bootstrap.servers", AT, "acks", "all", "enable.idempotence", true)); put(p, more);
        return new KafkaProducer<>(p, new StringSerializer(), new StringSerializer());
    }
    static Consumer<String, String> consumer(String group, Object... more) {
        var p = new HashMap<String, Object>(Map.of("bootstrap.servers", AT, "group.id", group, "enable.auto.commit", false, "auto.offset.reset", "earliest", "max.poll.records", 1)); put(p, more);
        return new KafkaConsumer<>(p, new StringDeserializer(), new StringDeserializer());
    }
    private static void put(Map<String, Object> p, Object[] more) { for (int i = 0; i < more.length; i += 2) p.put((String) more[i], more[i + 1]); }

    /** 지금 토픽에 남은 것을 처음부터 끝까지 읽어요. 진행 위치는 건드리지 않아요. */
    List<ConsumerRecord<String, String>> all(Object... more) {
        try (var c = consumer("look-" + UUID.randomUUID(), more)) {
            var parts = c.partitionsFor(name).stream().map(i -> new TopicPartition(name, i.partition())).toList();
            c.assign(parts); c.seekToBeginning(parts); var end = c.endOffsets(parts); var out = new ArrayList<ConsumerRecord<String, String>>();
            for (long stop = System.nanoTime() + 5_000_000_000L; System.nanoTime() < stop && parts.stream().anyMatch(p -> c.position(p) < end.get(p)); ) c.poll(Duration.ofMillis(200)).forEach(out::add);
            return out;
        }
    }
    int count() { return all().size(); }
    void send(String key, String body) throws Exception { try (var p = producer()) { p.send(new ProducerRecord<>(name, key, body)).get(10, TimeUnit.SECONDS); } }
    long committed(String group) throws Exception {
        try (var admin = Admin.create(Map.of("bootstrap.servers", AT))) { var m = admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get(); var o = m.get(new TopicPartition(name, 0)); return o == null ? 0 : o.offset(); }
    }
}
