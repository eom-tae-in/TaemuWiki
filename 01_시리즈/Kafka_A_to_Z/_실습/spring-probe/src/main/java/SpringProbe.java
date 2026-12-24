import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;

public class SpringProbe {
    public static void main(String[] args) throws Exception {
        String bs = args[0];
        if (!bs.matches("127[.]0[.]0[.]1:[0-9]+"))
            throw new IllegalArgumentException();
        String topic = "lab06-spring";
        String group = "lab06-spring-" + UUID.randomUUID();
        var producer = new DefaultKafkaProducerFactory<String,String>(
                Map.of("bootstrap.servers", bs, "acks", "all",
                       "key.serializer", StringSerializer.class,
                       "value.serializer", StringSerializer.class));
        var consumer = new DefaultKafkaConsumerFactory<String,String>(
                Map.of("bootstrap.servers", bs, "group.id", group,
                       "enable.auto.commit", false,
                       "auto.offset.reset", "earliest",
                       "key.deserializer", StringDeserializer.class,
                       "value.deserializer", StringDeserializer.class));
        // #region listener
        var received = new CompletableFuture<String>();
        var props = new ContainerProperties(topic);
        props.setAckMode(ContainerProperties.AckMode.RECORD);
        props.setMessageListener((MessageListener<String,String>) r ->
                received.complete(r.key() + "|" + r.value()));
        var listener = new KafkaMessageListenerContainer<>(consumer, props);
        var template = new KafkaTemplate<>(producer);
        // #endregion
        try (var admin = Admin.create(Map.of("bootstrap.servers", bs))) {
            // #region check
            listener.start();
            var sent = template.send(topic, 0, "A:R1", "E1,200")
                    .get(20, TimeUnit.SECONDS);
            String seen = received.get(35, TimeUnit.SECONDS);
            if (!"A:R1|E1,200".equals(seen)
                    || sent.getRecordMetadata().offset() != 0)
                throw new AssertionError("use an empty single-partition topic");
            var tp = new TopicPartition(topic, 0);
            long start = System.nanoTime();
            long limit = Duration.ofSeconds(15).toNanos();
            while (System.nanoTime() - start < limit) {
                var offsets = admin.listConsumerGroupOffsets(group)
                        .partitionsToOffsetAndMetadata()
                        .get(5, TimeUnit.SECONDS);
                var stored = offsets.get(tp);
                if (stored != null && stored.offset() == 1) {
                    System.out.println(
                            "sent=0 received=" + seen + " committed=1");
                    return;
                }
                Thread.sleep(100);
            }
            // #endregion
            throw new AssertionError("group commit not observed");
        } finally {
            listener.stop();
            template.destroy();
            producer.destroy();
        }
    }
}
