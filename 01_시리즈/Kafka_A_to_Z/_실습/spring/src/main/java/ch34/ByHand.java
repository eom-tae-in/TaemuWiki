package ch34;

import static lab.Lab.*;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.errors.RecordDeserializationException;
import org.apache.kafka.common.serialization.*;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;

/** 스프링 없이: 예외가 알려 주는 자리와 원본 바이트로 격리하고 다음으로 넘어가요. */
public class ByHand {
    public static void main(String[] args) throws Exception {
        String topic = topic("hand", 1), dlt = exact(topic + "-dlt", 1), group = group("hand"); var got = new ArrayList<String>();
        try (var p = producer()) { send(p, topic, 0, "A:R1", CannotRead.good("E1", "R1")); send(p, topic, 0, "A:R2", CannotRead.BROKEN); send(p, topic, 0, "A:R3", CannotRead.good("E3", "R3")); }
        var settings = config("bootstrap.servers", BS, "group.id", group, "enable.auto.commit", "false", "auto.offset.reset", "earliest");
        try (var bytes = new org.apache.kafka.clients.producer.KafkaProducer<>(config("bootstrap.servers", BS), new ByteArraySerializer(), new ByteArraySerializer());
             var c = new KafkaConsumer<>(settings, new StringDeserializer(), new JacksonJsonDeserializer<>(RideReturned.class, false))) {
            c.subscribe(List.of(topic));
            while (got.size() < 2) {
                // #region loop
                try {
                    for (var r : c.poll(Duration.ofSeconds(1))) got.add(r.value().eventId());
                    c.commitSync();
                } catch (RecordDeserializationException e) {
                    // 여기까지 정상으로 읽은 것은 이미 앞의 poll이 돌려줬어요
                    String where = e.topicPartition() + "@" + e.offset();
                    say("못 읽음  %s, %s 쪽", where, e.origin());
                    var copy = new ProducerRecord<>(dlt,
                            array(e.keyBuffer()), array(e.valueBuffer()));
                    copy.headers().add("origin", where.getBytes());
                    bytes.send(copy).get();                          // 격리의 답을 받고 나서
                    c.seek(e.topicPartition(), e.offset() + 1);      // 다음 것으로 넘어가요
                }
                // #endregion
            }
            c.commitSync();
        }
        say("받은 것 %s, 저장된 위치 %d", got, saved(group, topic, 0));
        say("격리된 값이 원본과 %s", all(dlt).get(0).value().equals(CannotRead.BROKEN) ? "같음" : "다름");
    }
    static byte[] array(java.nio.ByteBuffer b) { if (b == null) return null; var out = new byte[b.remaining()]; b.duplicate().get(out); return out; }
}
