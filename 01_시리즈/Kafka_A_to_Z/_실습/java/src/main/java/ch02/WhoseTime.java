package ch02;

import static lab.Lab.*;

import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 레코드의 timestamp에 누구의 시계가 적히는지 토픽 설정 둘로 견줘요. */
public class WhoseTime {
    public static void main(String[] args) throws Exception {
        var returnedAt = Instant.now().minus(Duration.ofHours(3));                 // 세 시간 전에 반납했어요
        for (String type : List.of("CreateTime", "LogAppendTime")) {
            String topic = topic("time", 1, "message.timestamp.type=" + type);
            try (var producer = producer(); var consumer = consumer(group("time"))) {
                producer.send(new ProducerRecord<>(topic, 0, returnedAt.toEpochMilli(), "A:R1", "E1,200")).get(20, TimeUnit.SECONDS);
                consumer.subscribe(List.of(topic));
                var r = take(consumer, 1).getFirst();
                long hours = Math.round(Duration.between(Instant.ofEpochMilli(r.timestamp()), Instant.now()).toMinutes() / 60.0);
                say("%-14s 레코드의 시각: %s", type, hours == 0 ? "방금 (브로커가 받은 때)" : hours + "시간 전 (보낸 쪽이 적은 때)");
            }
        }
    }
}
