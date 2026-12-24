import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.NotEnoughReplicasException;
import org.apache.kafka.common.serialization.StringSerializer;

public class ReplicaProbe {
    static final List<String> NAMES = List.of("lab06-ha", "lab06-strict");

    static void ready(Admin admin, int n, String stage) throws Exception {
        long start = System.nanoTime();
        while (System.nanoTime() - start < 65_000_000_000L) {
            try {
                var map = admin.describeTopics(NAMES).allTopicNames().get(6, TimeUnit.SECONDS);
                var seen = NAMES.stream().map(t -> map.get(t).partitions().get(0)).toList();
                if (seen.stream().allMatch(x -> x.isr().size() == n && x.leader() != null &&
                        x.leader().id() > 0 && (n == 3 || x.leader().id() != 1))) {
                    System.out.println(stage + " ISR=" + n + " leaders=" +
                            seen.stream().map(x -> x.leader().id()).toList());
                    return;
                }
            } catch (ExecutionException | TimeoutException transientError) {
                System.err.println(transientError);
            }
            Thread.sleep(300);
        }
        throw new AssertionError("leader or ISR did not settle");
    }

    static long end(Admin admin, String name) throws Exception {
        var tp = new TopicPartition(name, 0);
        return admin.listOffsets(Map.of(tp, OffsetSpec.latest())).all()
                .get(15, TimeUnit.SECONDS).get(tp).offset();
    }

    public static void main(String[] args) throws Exception {
        String bs = args[0], stage = args[1], id = args[2];
        if (!bs.matches("127[.]0[.]0[.]1:[0-9]+(,127[.]0[.]0[.]1:[0-9]+){2}"))
            throw new IllegalArgumentException("local lab only");
        var p = new Properties();
        p.put("bootstrap.servers", bs);
        p.put("acks", "all");
        p.put("retries", "0");
        p.put("enable.idempotence", "false");
        p.put("request.timeout.ms", "4500");
        p.put("delivery.timeout.ms", "7000");
        try (var admin = Admin.create(Map.of("bootstrap.servers", bs));
             var producer = new KafkaProducer<String,String>(p,
                     new StringSerializer(), new StringSerializer())) {
            if (!id.equals(admin.describeCluster().clusterId().get(50, TimeUnit.SECONDS)))
                throw new AssertionError("check cluster identity");
            if (stage.equals("before")) {
                var specs = new ArrayList<NewTopic>();
                for (int i = 0; i < 2; i++) {
                    specs.add(new NewTopic(NAMES.get(i), Map.of(0, List.of(1, 2, 3)))
                            .configs(Map.of("min.insync.replicas", Integer.toString(2 + i))));
                }
                admin.createTopics(specs).all().get(40, TimeUnit.SECONDS);
            }
            boolean during = stage.equals("during");
            ready(admin, during ? 2 : 3, stage);
            for (String topic : NAMES) {
                boolean strict = topic.equals(NAMES.get(1));
                boolean shouldFail = during && strict;
                long expected = switch (stage) {
                    case "before" -> 0L;
                    case "during" -> 1L;
                    case "after" -> strict ? 1L : 2L;
                    default -> throw new IllegalArgumentException(stage);
                };
                if (!shouldFail && end(admin, topic) != expected)
                    throw new AssertionError("unexpected initial end for " + topic);
                try {
                    var result = producer.send(new ProducerRecord<>(topic, 0, "A:R1", stage))
                            .get(15, TimeUnit.SECONDS);
                    if (shouldFail || result.offset() != expected)
                        throw new AssertionError("unexpected write result");
                    System.out.println(topic + " ack offset=" + result.offset());
                } catch (ExecutionException ex) {
                    if (!shouldFail || !(ex.getCause() instanceof NotEnoughReplicasException))
                        throw ex;
                    System.out.println(topic + " NotEnoughReplicasException");
                }
                if (!shouldFail && end(admin, topic) != expected + 1)
                    throw new AssertionError("unexpected final end for " + topic);
            }
        }
    }
}
