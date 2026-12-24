package ch36;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.common.serialization.*;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

/** 집계의 결과 토픽에는 "늘어난 만큼"이 아니라 "지금 합계"가 와요. 더하면 틀려요. */
public class AddTwice {
    public static void main(String[] args) throws Exception {
        String topic = topic("rides", 1);
        try (var p = producer()) { for (int i = 1; i <= 100; i++) send(p, topic, 0, "A:R" + i, "E" + i + " 반납"); }
        for (var cache : new String[][] {{"바뀔 때마다 내보내기", "0"}, {"모았다가 내보내기(기본 10MB)", "10485760"}}) {
            String app = group("total"), out = topic("total", 1);
            var b = new StreamsBuilder();
            // #region out
            b.<String, String>stream(topic)
             .groupBy((ride, event) -> CountRides.region(ride))
             .count()
             .toStream()                                          // 표가 바뀔 때마다 한 줄
             .to(out, Produced.with(Serdes.String(), Serdes.Long()));
            // #endregion
            try (var s = run(b.build(), app, "statestore.cache.max.bytes", cache[1], "commit.interval.ms", 2000)) {
                await(30, "결과", () -> !numbers(out).isEmpty() && numbers(out).getLast() == 100);
                var got = numbers(out);
                // #region reader
                long added = 0, replaced = 0;
                for (long value : got) {
                    added += value;                             // 온 것을 더함
                    replaced = value;                           // 온 것으로 바꿔 적음
                }
                // #endregion
                say("%s결과 토픽 %d줄 %s", wide("[" + cache[0] + "]", 32), got.size(), got.size() > 6 ? got.subList(0, 4) + " …" : got);
                say("  더하면 %d, 바꿔 적으면 %d", added, replaced);
            }
        }
    }
    static List<Long> numbers(String topic) {
        try (var c = new org.apache.kafka.clients.consumer.KafkaConsumer<>(config("enable.auto.commit", "false"), new StringDeserializer(), new LongDeserializer())) {
            var tp = new org.apache.kafka.common.TopicPartition(topic, 0); c.assign(List.of(tp)); c.seekToBeginning(List.of(tp)); long end = c.endOffsets(List.of(tp)).get(tp);
            var got = new ArrayList<Long>(); while (c.position(tp) < end) c.poll(java.time.Duration.ofMillis(200)).forEach(r -> got.add(r.value())); return got;
        }
    }
}
