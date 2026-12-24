package ch36;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.processor.api.*;
import org.apache.kafka.streams.processor.api.Record;
import org.apache.kafka.streams.state.*;

/** 이미 본 대여를 영원히 기억하면 저장소가 끝없이 커져요. 7일만 기억하면 8일 뒤에 다시 온 것을 또 세요. */
public class ForgetOld {
    static final Duration KEEP = Duration.ofDays(7);

    // #region first
    /** 7일 안에 본 적 없는 대여만 다음으로 보내요. */
    static class FirstOnly
            extends ContextualProcessor<String, String, String, String> {
        WindowStore<String, String> seen;
        @Override public void init(ProcessorContext<String, String> c) {
            super.init(c); seen = c.getStateStore("seen");
        }
        @Override public void process(Record<String, String> r) {
            long now = r.timestamp();
            try (var before = seen.fetch(r.key(), now - KEEP.toMillis(), now)) {
                if (before.hasNext()) return;              // 최근에 셌어요
            }
            seen.put(r.key(), r.value(), now);
            context().forward(r);
        }
    }
    // #endregion

    public static void main(String[] args) {
        var b = new StreamsBuilder();
        // #region wire
        b.addStateStore(Stores.windowStoreBuilder(
                Stores.persistentWindowStore("seen", KEEP, KEEP, false),
                Serdes.String(), Serdes.String()));
        b.<String, String>stream("returns")
         .process(FirstOnly::new, "seen")
         .groupBy((ride, event) -> CountRides.region(ride))
         .count(Materialized.as("returned"));
        // #endregion
        try (var d = driver(b.build())) {
            var in = in(d, "returns"); var start = Instant.parse("2026-12-01T01:00:00Z");
            say("%s%s%s", wide("반납 토픽에 온 것", 34), wide("A의 반납 수", 14), "기억하는 대여");
            step(d, in, "12월 1일  A:R1 E1", "A:R1", start);
            step(d, in, "12월 1일  A:R1 E1 다시", "A:R1", start.plusSeconds(60));
            for (int day = 2; day <= 9; day++) in.pipeInput("A:X" + day, "E", start.plus(Duration.ofDays(day - 1)));
            step(d, in, "12월 9일까지 다른 대여 8건", null, null);
            step(d, in, "12월 9일  A:R1 E1을 다시 넣음", "A:R1", start.plus(Duration.ofDays(8)).plusSeconds(60));
        }
    }
    static void step(TopologyTestDriver d, TestInputTopic<String, String> in, String what, String key, Instant at) {
        if (key != null) in.pipeInput(key, "E1", at);
        var kept = new java.util.TreeSet<String>(); try (var it = d.<String, String>getWindowStore("seen").all()) { it.forEachRemaining(kv -> kept.add(kv.key.key())); }
        say("%s%s%d건 (%s)", wide(what, 34), wide(d.<String, Long>getKeyValueStore("returned").get("A"), 14), kept.size(), kept.size() < 3 ? kept.first() : kept.first() + " … " + kept.last());
    }
}
