package ch02;

import static java.nio.charset.StandardCharsets.UTF_8;
import static lab.Lab.*;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 레코드 하나를 보내고, 소비자가 받은 모든 칸을 이름과 함께 적어요. */
public class OneRecord {
    public static void main(String[] args) throws Exception {
        String topic = topic("record", 3);
        try (var producer = producer(); var consumer = consumer(group("record"))) {
            // #region send
            var record = new ProducerRecord<>(topic, "A:R1", "E1,200");   // 토픽, 키, 값
            record.headers().add("correlation-id", "demo-return-1".getBytes(UTF_8));
            var where = producer.send(record).get(20, TimeUnit.SECONDS);
            // #endregion
            say("보낸 쪽이 받은 답: 파티션 %d, 오프셋 %d", where.partition(), where.offset());

            consumer.subscribe(List.of(topic));
            var r = take(consumer, 1).getFirst();
            say("받은 쪽이 본 레코드");
            say("  topic      %s", r.topic().replaceAll("-[0-9a-f]{4}$", ""));
            say("  partition  %d", r.partition());
            say("  offset     %d", r.offset());
            say("  timestamp  %s (%s)", Instant.ofEpochMilli(r.timestamp()).isAfter(Instant.now().minusSeconds(60)) ? "방금" : "옛날", r.timestampType());
            say("  key        %s (%d바이트)", r.key(), r.serializedKeySize());
            say("  value      %s (%d바이트)", r.value(), r.serializedValueSize());
            for (var h : r.headers()) say("  header     %s = %s", h.key(), new String(h.value(), UTF_8));
        }
    }
}
