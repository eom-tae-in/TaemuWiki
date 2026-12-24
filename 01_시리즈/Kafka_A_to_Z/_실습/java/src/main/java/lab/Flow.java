package lab;

import static lab.Lab.*;

import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.kafka.common.serialization.*;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.state.*;

/** Kafka Streams 앱을 켜고 끄는 되풀이를 모아 뒀어요. 실험에서 바꾸는 설정은 그 실험의 코드에 적어요. */
public final class Flow {
    private Flow() {}

    /** 문자열 키와 값을 쓰는 기본 설정. more는 이름과 값을 번갈아 적어요. */
    public static Properties settings(String app, Object... more) {
        var p = new Properties();
        p.put("application.id", app);
        p.put("bootstrap.servers", BS.isEmpty() ? "127.0.0.1:1" : Lab.local(BS));    // 드라이버로 돌리면 붙지 않아요
        p.put("default.key.serde", Serdes.StringSerde.class.getName());
        p.put("default.value.serde", Serdes.StringSerde.class.getName());
        p.put("state.dir", Objects.requireNonNullElse(System.getenv("RUN"), System.getProperty("java.io.tmpdir")) + "/streams");
        p.put("session.timeout.ms", "6000");                     // 기본은 45초. Streams는 close해도 나간다고 알리지 않아서, 곧바로 다시 켜면 이만큼 기다려요
        p.put("heartbeat.interval.ms", "2000");
        p.put("commit.interval.ms", "200");                      // 기본은 30초예요
        p.put("statestore.cache.max.bytes", "0");                // 바뀔 때마다 내보내게 해요. 기본은 10MB를 모아요
        p.put("windowstore.changelog.additional.retention.ms", Long.toString(3650L * 24 * 3600 * 1000));    // 기본은 하루. 정해 둔 날짜(2026-12-01)로 하는 실험이라, 나중에 돌려도 브로커가 옛것으로 보고 지우지 않게 해요
        for (int i = 0; i < more.length; i += 2) p.put(more[i], more[i + 1].toString());
        return p;
    }

    /** 브로커 없이 한 건씩 넣어 보는 도구 */
    public static TopologyTestDriver driver(Topology t, Object... more) { return new TopologyTestDriver(t, settings(group("driver"), more), java.time.Instant.EPOCH); }
    public static TestInputTopic<String, String> in(TopologyTestDriver d, String topic) { return d.createInputTopic(topic, new StringSerializer(), new StringSerializer()); }
    public static TestOutputTopic<String, String> out(TopologyTestDriver d, String topic) { return d.createOutputTopic(topic, new StringDeserializer(), new StringDeserializer()); }

    /** 앱을 켜고 RUNNING이 될 때까지 기다려요. */
    public static KafkaStreams run(Topology t, String app, Object... more) throws Exception {
        var s = new KafkaStreams(t, settings(app, more));
        s.start();
        await(60, app + "이 켜지기", () -> s.state() == KafkaStreams.State.RUNNING);
        return s;
    }

    public static <V> ReadOnlyKeyValueStore<String, V> store(KafkaStreams s, String name) { return s.store(StoreQueryParameters.fromNameAndType(name, QueryableStoreTypes.keyValueStore())); }

    /** 저장소에 있는 것을 키 순서로 모두 꺼내요. */
    public static <V> SortedMap<String, V> dump(ReadOnlyKeyValueStore<String, V> store) {
        var m = new TreeMap<String, V>();
        try (var it = store.all()) { it.forEachRemaining(kv -> m.put(kv.key, kv.value)); }
        return m;
    }

    /** 저장소에 있는 수를 모두 더해요. */
    public static long sum(KafkaStreams s, String name) { return Flow.<Long>dumpAll(s, name).stream().mapToLong(Long::longValue).sum(); }
    static <V> List<V> dumpAll(KafkaStreams s, String name) {
        var all = new ArrayList<V>();                            // 파티션마다 따로 있는 칸을 합치지 않고 모아요
        try (var it = Flow.<V>store(s, name).all()) { it.forEachRemaining(kv -> all.add(kv.value)); }
        return all;
    }

    /** 이 앱이 브로커에 만든 토픽. 앱 이름은 떼고 보여 줘요. */
    public static List<String> made(String app) throws Exception {
        try (var a = admin()) { return a.listTopics().names().get().stream().filter(n -> n.startsWith(app + "-")).map(n -> n.substring(app.length() + 1)).sorted().toList(); }
    }

    /** 앱이 입력 토픽과 자기가 만든 다시 나누는 토픽을 모두 끝까지 읽고 위치를 저장했는지 */
    public static boolean caught(String app, String... topics) throws Exception {
        try (var a = admin()) {
            var names = new ArrayList<>(List.of(topics)); made(app).stream().filter(n -> n.endsWith("-repartition")).forEach(n -> names.add(app + "-" + n));
            var ask = new HashMap<org.apache.kafka.common.TopicPartition, org.apache.kafka.clients.admin.OffsetSpec>();
            for (var d : a.describeTopics(names).allTopicNames().get().values()) for (var p : d.partitions()) ask.put(new org.apache.kafka.common.TopicPartition(d.name(), p.partition()), org.apache.kafka.clients.admin.OffsetSpec.latest());
            var ends = a.listOffsets(ask).all().get(); var at = a.listConsumerGroupOffsets(app).partitionsToOffsetAndMetadata().get();
            return ends.entrySet().stream().allMatch(e -> e.getValue().offset() == 0 || at.get(e.getKey()) != null && at.get(e.getKey()).offset() >= e.getValue().offset());
        }
    }

    public static void wipe(String app) throws Exception {
        Path dir = Path.of(settings(app).getProperty("state.dir"), app); if (!Files.exists(dir)) return;
        try (var all = Files.walk(dir)) { for (Path p : all.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) Files.delete(p); }
    }
}
