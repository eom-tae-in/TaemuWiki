package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

/** 10건을 센 뒤 위치를 저장하기 전에 죽어요. 다시 켜면 몇일까요? 바깥에 보낸 문자는 몇 통일까요? */
public class CrashCount {
    static Topology topology(String topic, String out, String sms, boolean crash) {
        var b = new StreamsBuilder();
        // #region topology
        b.<String, String>stream(topic)
         .peek((rider, event) -> outside(sms, event)) // 문자 회사를 부른 셈이에요
         .groupByKey()
         .count(Materialized.as("by-rider"))
         .toStream()
         .peek((rider, n) -> { if (crash && n == 10) die(); })
         .to(out, Produced.with(Serdes.String(), Serdes.Long()));
        // #endregion
        return b.build();
    }
    static org.apache.kafka.clients.producer.KafkaProducer<String, String> phone;
    static void outside(String sms, String event) { try { send(phone, sms, 0, event, "문자"); } catch (Exception e) { throw new RuntimeException(e); } }
    static void die() { Thread.ofPlatform().start(() -> { try { Thread.sleep(1500); } catch (Exception e) { } Runtime.getRuntime().halt(7); }); }   // 변경 기록이 브로커에 닿을 만큼 기다렸다가 죽어요

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { phone = producer(); new KafkaStreams(topology(a[0], a[1], a[2], true), settings(a[3], "processing.guarantee", a[4], "commit.interval.ms", 30_000, "session.timeout.ms", 6000, "producer.transaction.timeout.ms", 60_000)).start(); Thread.sleep(60_000); return; }
        for (String g : new String[] {"at_least_once", "exactly_once_v2"}) {
            String topic = topic("returns", 1), out = topic("count", 1), sms = topic("sms", 1), app = group("crash");
            try (var p = producer()) { for (int i = 1; i <= 10; i++) send(p, topic, 0, "U1", "E" + i); }
            // 커밋을 30초 뒤로 미뤄 두고, 10건을 센 뒤 죽게 해요
            check(spawn(CrashCount.class, topic, out, sms, app, g).waitFor() == 7, "죽지 않았어요"); Counter.empty(app); phone = producer();
            try (var s = run(topology(topic, out, sms, false), app, "processing.guarantee", g)) {
                await(60, "끝까지", () -> { Long at = saved(app, topic, 0); return at != null && at >= 10; });
                say("[%s]", g);
                say("  저장소의 U1 = %s, 결과 토픽의 마지막 값 = %s", store(s, "by-rider").get("U1"), last(out, "read_committed"));
                say("  문자 %d통", all(sms).size());
            }
            phone.close();
        }
    }
    static String last(String topic, String isolation) {
        try (var c = new org.apache.kafka.clients.consumer.KafkaConsumer<>(config("enable.auto.commit", "false", "isolation.level", isolation), new org.apache.kafka.common.serialization.StringDeserializer(), new org.apache.kafka.common.serialization.LongDeserializer())) {
            var tp = new org.apache.kafka.common.TopicPartition(topic, 0); c.assign(java.util.List.of(tp)); c.seekToBeginning(java.util.List.of(tp)); long end = c.endOffsets(java.util.List.of(tp)).get(tp); Long[] last = {null};
            while (c.position(tp) < end) c.poll(java.time.Duration.ofMillis(200)).forEach(r -> last[0] = r.value()); return "" + last[0];
        }
    }
}
