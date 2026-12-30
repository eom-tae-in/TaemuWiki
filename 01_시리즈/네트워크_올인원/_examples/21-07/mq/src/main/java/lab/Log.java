package lab;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;

/** Kafka의 기록(log)에 적고 읽어요.
 *    make               'orders'를 두 갈래(partition)로 만들어요
 *    send 개수          적어요
 *    read 모임 [이름]    그 모임이 아직 안 읽은 것을 읽어요
 *    back 모임          그 모임의 읽은 자리를 맨 앞으로 되돌려요 */
public class Log {
    static final String T = "orders", AT = "mq.example.com:9092";
    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "make" -> { try (var admin = Admin.create(Map.<String, Object>of("bootstrap.servers", AT))) {
                admin.createTopics(List.of(new NewTopic(T, 2, (short) 1))).all().get(); } }
            case "send" -> { try (var p = new KafkaProducer<>(Map.<String, Object>of("bootstrap.servers", AT), new StringSerializer(), new StringSerializer())) {
                for (int i = 1; i <= Integer.parseInt(a[1]); i++) p.send(new ProducerRecord<>(T, "user-" + i % 7, "주문 " + i)); }
                System.out.println(a[1] + "건을 적음"); }
            case "read" -> { try (var c = open(a[1])) {
                c.subscribe(List.of(T)); int n = 0; long until = System.nanoTime() + 6_000_000_000L;
                while (System.nanoTime() < until) { int got = c.poll(Duration.ofMillis(200)).count(); if (got > 0) { n += got; until = Math.min(until, System.nanoTime() + 1_500_000_000L); } }
                c.commitSync(); System.out.println((a.length > 2 ? a[2] : a[1]) + ": " + n + "건 읽음"); } }
            case "back" -> { try (var admin = Admin.create(Map.<String, Object>of("bootstrap.servers", AT))) {
                var zero = new HashMap<org.apache.kafka.common.TopicPartition, OffsetAndMetadata>();
                for (int i = 0; i < 2; i++) zero.put(new org.apache.kafka.common.TopicPartition(T, i), new OffsetAndMetadata(0));
                admin.alterConsumerGroupOffsets(a[1], zero).all().get(); System.out.println(a[1] + ": 처음으로 되돌림"); } }
        }
    }
    static KafkaConsumer<String, String> open(String group) {
        return new KafkaConsumer<>(Map.of("bootstrap.servers", AT, "group.id", group, "auto.offset.reset", "earliest", "enable.auto.commit", false,
            "group.protocol", "consumer"), new StringDeserializer(), new StringDeserializer());
    }
}
