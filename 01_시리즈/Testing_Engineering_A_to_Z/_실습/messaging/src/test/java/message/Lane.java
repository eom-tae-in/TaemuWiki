package message;

import bike.reward.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.springframework.kafka.core.*;

import java.util.*;
import java.util.concurrent.TimeUnit;

/** 테스트 하나만 쓰는 통로. 토픽과 그룹의 이름이 테스트마다 달라요. */
public class Lane implements AutoCloseable {
    // #region names
    public final String topic = "reward-" + UUID.randomUUID();
    public final String group = "g-" + topic;
    // #endregion
    final TopicPartition part = new TopicPartition(topic, 0);
    final Admin admin;
    final Producer<String, String> producer;
    public Lane(ProducerFactory<String, String> kafka) throws Exception {
        admin = Admin.create(Map.of("bootstrap.servers", Containers.KAFKA.getBootstrapServers()));
        admin.createTopics(List.of(new NewTopic(topic, 1, (short) 1))).all().get(20, TimeUnit.SECONDS);
        producer = kafka.createProducer();
    }

    public static String event(String id, String ride, int points) {
        return """
                {"eventId":"%s","schema":1,"tenant":"A","rideId":"%s","rider":"U1","rule":"RETURN","points":%d}""".formatted(id, ride, points);
    }
    public void send(String key, String body) throws Exception { producer.send(new ProducerRecord<>(topic, key, body)).get(10, TimeUnit.SECONDS); }

    // #region done
    /** 보낸 것이 어디까지 있고, 그룹이 어디까지 끝냈다고 적었는지 물어요. */
    public long end() throws Exception {
        return admin.listOffsets(Map.of(part, OffsetSpec.latest()))
                .partitionResult(part).get(5, TimeUnit.SECONDS).offset();
    }
    public long committed() throws Exception {
        var at = admin.listConsumerGroupOffsets(group)
                .partitionsToOffsetAndMetadata().get(5, TimeUnit.SECONDS).get(part);
        return at == null ? 0 : at.offset();
    }
    public boolean done() throws Exception { return committed() == end(); }
    // #endregion

    @Override public void close() { producer.close(); admin.deleteTopics(List.of(topic)); admin.close(); }
}
