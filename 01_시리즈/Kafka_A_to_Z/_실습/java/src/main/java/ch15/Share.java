package ch15;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.serialization.StringDeserializer;

/** 파티션 하나를 셋이 함께 읽는 Share Group. 한 건씩 받아 완료, 되돌림, 거절을 따로 알려요. */
public class Share {
    static String topic, group;
    public static void main(String[] args) throws Exception {
        together(); oneByOne(); lockExpires();
    }

    static KafkaShareConsumer<String, String> sharer(Object... more) {
        var p = config("group.id", group, "share.acknowledgement.mode", "explicit", "share.acquire.mode", "record_limit", "max.poll.records", 1); p.putAll(config(more));
        var c = new KafkaShareConsumer<>(p, new StringDeserializer(), new StringDeserializer()); c.subscribe(List.of(topic)); return c;
    }

    static void prepare(String name, int count, String... groupSettings) throws Exception {
        topic = topic(name, 1); group = group(name);
        try (var admin = admin()) {
            var ops = new ArrayList<AlterConfigOp>(); ops.add(op("share.auto.offset.reset", "earliest"));
            for (String s : groupSettings) ops.add(op(s.split("=")[0], s.split("=")[1]));
            admin.incrementalAlterConfigs(Map.of(new ConfigResource(ConfigResource.Type.GROUP, group), ops)).all().get(10, TimeUnit.SECONDS);
        }
        try (var producer = producer("batch.size", 0)) { for (int i = 1; i <= count; i++) send(producer, topic, 0, "A:B17", "E" + i); }
    }
    static AlterConfigOp op(String k, String v) { return new AlterConfigOp(new ConfigEntry(k, v), AlterConfigOp.OpType.SET); }

    /** 파티션은 하나인데 세 명이 나눠 받아요. 한 건에 50ms가 걸려요. */
    static void together() throws Exception {
        prepare("share-together", 30);
        var got = new ConcurrentHashMap<String, Integer>(); var finished = new ConcurrentLinkedQueue<Integer>(); var random = new Random(6);
        var pool = Executors.newFixedThreadPool(3); long t0 = System.nanoTime(); var started = new ConcurrentLinkedQueue<Long>();
        for (int i = 1; i <= 3; i++) { String who = "일꾼" + i; int slow = random.nextInt(40); pool.submit(() -> {
            try (var c = sharer()) {
                while (finished.size() < 30) for (var r : c.poll(Duration.ofMillis(200))) {
                    started.add(System.nanoTime()); Thread.sleep(30 + slow + ThreadLocalRandom.current().nextInt(30));
                    c.acknowledge(r, AcknowledgeType.ACCEPT); got.merge(who, 1, Integer::sum); finished.add(Integer.parseInt(r.value().substring(1)));
                }
            } catch (Exception e) { e.printStackTrace(); }
            return null; }); }
        pool.shutdown(); check(pool.awaitTermination(60, TimeUnit.SECONDS), "안 끝남");
        say("파티션 1개를 셋이: %s", new TreeMap<>(got));
        say("끝난 순서: %s …", finished.stream().limit(10).toList());
    }

    /** 결과마다 다르게 알려요. */
    static void oneByOne() throws Exception {
        prepare("share-ack", 3);
        var tries = new HashMap<String, Integer>();
        try (var c = sharer()) {
            long until = System.nanoTime() + 6_000_000_000L;
            while (System.nanoTime() < until) for (var r : c.poll(Duration.ofMillis(200))) {
                // #region ack
                AcknowledgeType result = switch (r.value()) {
                    case "E1" -> AcknowledgeType.ACCEPT;              // 끝냈어요
                    case "E2" -> AcknowledgeType.RELEASE;             // 지금은 못 해요. 다시 주세요
                    default -> AcknowledgeType.REJECT;                // 고칠 수 없는 레코드예요
                };
                c.acknowledge(r, result);
                c.commitSync();
                // #endregion
                say("%s 받음(%d번째 전달) → %s", r.value(), r.deliveryCount().orElse((short) 0), result);
            }
        }
        say("6초 동안 더 오지 않음");
    }

    /** 받아 놓고 아무 말도 안 하면 잠금이 풀려 다른 사람에게 가요. */
    static void lockExpires() throws Exception {
        prepare("share-lock", 1, "share.record.lock.duration.ms=2000");
        try (var slow = sharer(); var other = sharer()) {
            ConsumerRecord<String, String> held = null;
            while (held == null) for (var r : slow.poll(Duration.ofMillis(200))) held = r;
            long t0 = System.nanoTime();
            ConsumerRecord<String, String> again = null;
            while (again == null) for (var r : other.poll(Duration.ofMillis(100))) again = r;
            say("첫 일꾼이 %s을 받고 멈춤 → %.1f초 뒤 다른 일꾼에게 %s(%d번째 전달)", held.value(), (System.nanoTime() - t0) / 1e9, again.value(), again.deliveryCount().orElse((short) 0));
            slow.acknowledge(held, AcknowledgeType.ACCEPT);
            say("첫 일꾼이 이제야 완료를 알림 → %s", answer(slow.commitSync()));
            other.acknowledge(again, AcknowledgeType.ACCEPT);
            say("지금 맡은 일꾼이 완료를 알림 → %s", answer(other.commitSync()));
        }
    }
    static String answer(Map<?, Optional<org.apache.kafka.common.KafkaException>> told) { return told.isEmpty() ? "답 없음" : told.values().iterator().next().map(e -> e.getClass().getSimpleName()).orElse("받아 줌"); }
}
