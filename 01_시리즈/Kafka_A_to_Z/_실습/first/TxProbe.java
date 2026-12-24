import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;

public class TxProbe {
    static final TopicPartition IN = new TopicPartition("lab06-returns", 0);
    static final TopicPartition OUT = new TopicPartition("lab06-tx", 0);

    static KafkaConsumer<String,String> reader(String bs, String group, String isolation) {
        var p = new Properties();
        p.put("bootstrap.servers", bs);
        p.put("group.id", group);
        p.put("enable.auto.commit", "false");
        p.put("auto.offset.reset", "earliest");
        p.put("isolation.level", isolation);
        p.put("max.poll.records", "1");
        p.put("allow.auto.create.topics", "false");
        return new KafkaConsumer<>(p, new StringDeserializer(), new StringDeserializer());
    }

    static ConsumerRecords<String,String> readFirst(KafkaConsumer<String,String> c) {
        long start = System.nanoTime();
        while (System.nanoTime() - start < 25_000_000_000L) {
            var batch = c.poll(Duration.ofMillis(400));
            if (batch.isEmpty()) continue;
            if (batch.count() != 1 || batch.iterator().next().offset() != 0)
                throw new AssertionError("input must start at zero");
            return batch;
        }
        throw new AssertionError("input timed out");
    }

    static void expectOffset(KafkaConsumer<String,String> c, long wanted) throws InterruptedException {
        long start = System.nanoTime();
        while (System.nanoTime() - start < 15_000_000_000L) {
            var stored = c.committed(Set.of(IN)).get(IN);
            if (stored != null && stored.offset() == wanted) return;
            Thread.sleep(100);
        }
        throw new AssertionError("expected group offset " + wanted);
    }

    static List<String> visible(String bs, String level, long target) {
        try (var c = reader(bs, "lab06-view-" + UUID.randomUUID(), level)) {
            c.assign(List.of(OUT));
            c.seekToBeginning(List.of(OUT));
            var seen = new ArrayList<String>();
            long start = System.nanoTime();
            while (c.position(OUT) < target) {
                if (System.nanoTime() - start > 20_000_000_000L)
                    throw new AssertionError("output timed out");
                for (var r : c.poll(Duration.ofMillis(300))) seen.add(r.value());
            }
            return seen;
        }
    }

    public static void main(String[] args) throws Exception {
        String bs = args[0];
        if (!bs.matches("127[.]0[.]0[.]1:[0-9]+")) throw new IllegalArgumentException();
        var props = new Properties();
        props.put("bootstrap.servers", bs);
        props.put("transactional.id", "lab06-transform-slot0");
        props.put("acks", "all");
        try (var p = new KafkaProducer<String,String>(props,
                    new StringSerializer(), new StringSerializer());
             var c = reader(bs, "lab06-transform", "read_committed")) {
            p.initTransactions();
            c.subscribe(List.of(IN.topic()));
            var first = readFirst(c);
            c.commitSync(Map.of(IN, new OffsetAndMetadata(0L)));
            for (String action : List.of("abort", "commit")) {
                var batch = first;
                if (action.equals("commit")) {
                    c.seek(IN, 0L);
                    batch = readFirst(c);
                }
                var r = batch.iterator().next();
                p.beginTransaction();
                p.send(new ProducerRecord<>(OUT.topic(), 0, r.key(),
                        action + "-" + r.value())).get(15, TimeUnit.SECONDS);
                p.sendOffsetsToTransaction(batch.nextOffsets(), c.groupMetadata());
                boolean commit = action.equals("commit");
                if (commit) p.commitTransaction();
                else p.abortTransaction();
                expectOffset(c, commit ? 1 : 0);
                System.out.println(action + " groupNext=" + (commit ? 1 : 0));
            }
        }
        long end;
        try (var c = reader(bs, "lab06-bounds", "read_uncommitted")) {
            end = c.endOffsets(List.of(OUT)).get(OUT);
        }
        var raw = visible(bs, "read_uncommitted", end);
        var committed = visible(bs, "read_committed", end);
        System.out.println("raw=" + raw + " committed=" + committed);
        if (!raw.equals(List.of("abort-E1,200", "commit-E1,200"))
                || !committed.equals(List.of("commit-E1,200")))
            throw new AssertionError("check fresh topics and groups");
    }
}
