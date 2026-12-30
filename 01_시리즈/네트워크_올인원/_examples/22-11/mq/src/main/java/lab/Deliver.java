package lab;

import java.time.Duration;
import java.util.*;
import java.util.stream.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;

/** 1번부터 100번까지의 일을 받아 처리해요. 처리는 out 토픽에 적는 것이에요. 25번에서 죽었다가 다시 켜져요 */
class Deliver {
    static Consumer<String, String> consumer(String group, String level) {
        return new KafkaConsumer<>(Map.of("bootstrap.servers", "kafka:9092", "group.id", group, "auto.offset.reset", "earliest", "enable.auto.commit", false,
                "max.poll.records", 10, "session.timeout.ms", 6000, "heartbeat.interval.ms", 1000, "isolation.level", level), new StringDeserializer(), new StringDeserializer());
    }
    static Producer<String, String> producer(Map<String, Object> more) {
        var p = new HashMap<String, Object>(Map.of("bootstrap.servers", "kafka:9092", "acks", "all")); p.putAll(more);
        return new KafkaProducer<>(p, new StringSerializer(), new StringSerializer());
    }
    static void die(int n) { System.out.println(n + "번까지 처리하고 죽음"); System.out.flush(); Runtime.getRuntime().halt(1); }

    /** java … Deliver work 방식 [죽을 번호] */
    static void work(String how, int dieAt) throws Exception {
        boolean tx = how.equals("tx");
        try (var in = consumer(how, "read_committed"); var out = producer(tx ? Map.of("transactional.id", "worker") : Map.of())) {
            if (tx) out.initTransactions();
            in.subscribe(List.of("in"));
            for (int empty = 0, n = 0; n < 100 && empty < 20; ) {
                var got = in.poll(Duration.ofMillis(500)); if (got.isEmpty()) { empty++; continue; }        // 많아야 열 개씩
                if (how.equals("commit-first")) in.commitSync();                                                 // 받자마자 "다 했다"
                if (tx) out.beginTransaction();
                for (var r : got) {
                    n = Integer.parseInt(r.value()); out.send(new ProducerRecord<>("out-" + how, r.value())).get();
                    if (n == dieAt) die(n);
                }
                if (how.equals("work-first")) in.commitSync();                                                 // 다 하고 나서 "다 했다"
                if (tx) { var next = new HashMap<TopicPartition, OffsetAndMetadata>();
                    for (var p : got.partitions()) next.put(p, new OffsetAndMetadata(got.records(p).getLast().offset() + 1));
                    out.sendOffsetsToTransaction(next, in.groupMetadata()); out.commitTransaction(); }      // 결과와 "다 했다"를 함께
            }
        }
    }
    /** 결과를 세요: 빠진 번호와 두 번 된 번호 */
    static void count(String how, String level) {
        try (var in = consumer("count-" + UUID.randomUUID(), level)) {
            var p = List.of(new TopicPartition("out-" + how, 0)); in.assign(p); in.seekToBeginning(p);
            var seen = new TreeMap<Integer, Integer>(); int all = 0;
            for (int empty = 0; empty < 3; ) { var got = in.poll(Duration.ofMillis(500)); if (got.isEmpty()) empty++; for (var r : got) { all++; seen.merge(Integer.parseInt(r.value()), 1, Integer::sum); } }
            var lost = IntStream.rangeClosed(1, 100).filter(i -> !seen.containsKey(i)).boxed().toList();
            var twice = seen.entrySet().stream().filter(e -> e.getValue() > 1).map(Map.Entry::getKey).toList();
            System.out.println(how + (level.equals("read_committed") ? "" : "(취소된 것까지)") + ": 결과 " + all + "개, 빠진 것 " + lost + ", 두 번 된 것 " + twice);
        }
    }
    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "fill" -> { try (var p = producer(Map.of())) { for (int i = 1; i <= 100; i++) p.send(new ProducerRecord<>("in", "" + i)).get(); } }
            case "work" -> work(a[1], a.length > 2 ? Integer.parseInt(a[2]) : 0);
            case "count" -> count(a[1], a.length > 2 ? "read_uncommitted" : "read_committed");
        }
    }
}
