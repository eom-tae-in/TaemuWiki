package ch16;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** poll이 돌려준 건수, 브로커에 다녀온 횟수, position, 저장한 위치가 저마다 다르게 움직여요. */
public class PollSizes {
    public static void main(String[] args) throws Exception {
        String topic = topic("poll", 1), group = group("poll");
        var tp = new TopicPartition(topic, 0);
        try (var p = producer("linger.ms", 50)) { for (int i = 0; i < 1000; i++) p.send(new ProducerRecord<>(topic, "A:R" + i, "E" + i + ",200")); }
        say("poll  받은 건수  position  저장한 위치  브로커에 다녀온 횟수");
        // #region poll
        try (var c = consumer(group, "max.poll.records", 100)) {
            c.assign(List.of(tp));
            for (int n = 1; n <= 10; n++) {
                var records = c.poll(Duration.ofSeconds(5));
                show(n, records.count(), c.position(tp),
                        saved(group, topic, 0), trips(c));
                if (n == 5) c.commitSync();
            }
        }
        // #endregion
        one(1_000);
    }

    static void show(int n, int count, long position, Long saved, long trips) {
        if (n <= 3 || n == 6 || n == 10) say("%4d  %9d  %8d  %11s  %d", n, count, position, saved == null ? "없음" : saved, trips);
    }

    /** fetch.max.bytes와 max.partition.fetch.bytes보다 큰 한 건도 와요. 안 그러면 거기서 영영 멈추니까요. */
    static void one(int limit) throws Exception {
        String topic = topic("big", 1);
        try (var p = producer()) { send(p, topic, 0, "A:R1", "사진".repeat(20_000)); }
        try (var c = consumer(null, "max.partition.fetch.bytes", limit, "fetch.max.bytes", limit)) {
            c.assign(List.of(new TopicPartition(topic, 0)));
            say("한 번에 %,d바이트까지라고 정함 → 받은 한 건의 크기 %,d바이트", limit, take(c, 1).get(0).serializedValueSize());
        }
    }

    static long trips(KafkaConsumer<?, ?> c) {
        return c.metrics().entrySet().stream().filter(e -> e.getKey().name().equals("fetch-total") && e.getKey().group().equals("consumer-fetch-manager-metrics"))
                .mapToLong(e -> Math.round((Double) e.getValue().metricValue())).findFirst().orElse(-1);
    }
}
