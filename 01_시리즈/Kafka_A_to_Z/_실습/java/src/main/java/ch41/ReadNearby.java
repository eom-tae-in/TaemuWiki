package ch41;

import static lab.Lab.*;
import static lab.Trio.*;

import java.time.Duration;
import java.util.*;

/** 소비자가 자기 구역의 팔로워에게서 읽게 해요. 누구에게서 받았는지와, 보낸 뒤 받기까지 걸린 시간을 견줘요. */
public class ReadNearby {
    public static void main(String[] args) throws Exception {
        for (String rack : List.of("(없음)", "rack-3")) {
            String topic = placed("nearby", List.of(1, 2, 3), "min.insync.replicas=2");
            // #region rack
            var settings = rack.equals("(없음)") ? new Object[] {} : new Object[] {"client.rack", rack};
            // #endregion
            try (var c = consumer(null, settings); var p = producer("linger.ms", 0)) {
                var tp = new org.apache.kafka.common.TopicPartition(topic, 0); c.assign(List.of(tp)); c.seekToBeginning(List.of(tp));
                for (int i = 0; i < 20; i++) { send(p, topic, 0, "A:R1", "warm"); c.poll(Duration.ofMillis(200)); }
                var took = new ArrayList<Double>(); var before = bytes(c);
                for (int i = 0; i < 200; i++) {
                    long t = System.nanoTime(); send(p, topic, 0, "A:R1", "E" + i + "x".repeat(1000));
                    while (c.poll(Duration.ofMillis(500)).isEmpty()) if (System.nanoTime() - t > 10e9) throw new IllegalStateException("안 와요");
                    took.add((System.nanoTime() - t) / 1e6);
                }
                Collections.sort(took);
                var got = new TreeMap<String, Long>(); bytes(c).forEach((n, v) -> { long d = v - before.getOrDefault(n, 0L); if (d > 10_000) got.put(n, d / 1024); });
                say("client.rack %s 받은 곳(KB) %s, 받기까지 중앙값 %.1f ms", wide(rack, 7), got, took.get(100));
            }
        }
    }
    static Map<String, Long> bytes(org.apache.kafka.clients.consumer.KafkaConsumer<?, ?> c) {
        var out = new TreeMap<String, Long>();
        c.metrics().forEach((name, m) -> { if (name.group().equals("consumer-node-metrics") && name.name().equals("incoming-byte-total")) out.merge(name.tags().get("node-id"), ((Double) m.metricValue()).longValue(), Long::sum); });
        return out;
    }
}
