package ch36;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.processor.api.*;
import org.apache.kafka.streams.processor.api.Record;
import org.apache.kafka.streams.state.*;

/** 대여별로 나뉜 토픽에서 지역별로 세요. 다시 나누지 않으면 파티션마다 따로 세요. */
public class Repartition {
    // #region alone
    /** 받은 자리에서 바로 세요. 다른 파티션에서 누가 세는지 몰라요. */
    static class CountHere implements Processor<String, String, String, Long> {
        KeyValueStore<String, Long> store; ProcessorContext<String, Long> context;
        @Override public void init(ProcessorContext<String, Long> c) {
            context = c; store = c.getStateStore("here");
        }
        @Override public void process(Record<String, String> r) {
            String region = CountRides.region(r.key());
            long n = Objects.requireNonNullElse(store.get(region), 0L) + 1;
            store.put(region, n);
            context.forward(r.withKey(region).withValue(n));
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String topic = topic("rides", 3);
        try (var p = producer()) { for (int i = 0; i < 90; i++) send(p, topic, null, (i % 3 == 0 ? "B" : "A") + ":R" + i, "E" + i + " 반납"); }

        var alone = new StreamsBuilder();
        alone.addStateStore(Stores.keyValueStoreBuilder(Stores.inMemoryKeyValueStore("here"), Serdes.String(), Serdes.Long()));
        alone.<String, String>stream(topic).process(CountHere::new, "here");
        show("받은 자리에서 세기", topic, alone, "here");

        var again = new StreamsBuilder();
        // #region again
        again.<String, String>stream(topic)
             .groupBy((ride, event) -> CountRides.region(ride),  // 열쇠가 바뀌었어요
                      Grouped.as("by-region"))
             .count(Materialized.as("regions"));
        // #endregion
        show("다시 나눠서 세기", topic, again, "regions");
    }

    static void show(String what, String topic, StreamsBuilder b, String store) throws Exception {
        String app = group("count");
        try (var s = run(b.build(), app)) {
            await(30, "모두 세기", () -> sum(s, store) == 90);
            say("[%s]", what);
            for (var task : s.metadataForLocalThreads().stream().flatMap(m -> m.activeTasks().stream()).sorted(Comparator.comparing(m -> m.taskId().toString())).toList()) {
                var part = s.store(StoreQueryParameters.<ReadOnlyKeyValueStore<String, Long>>fromNameAndType(store, QueryableStoreTypes.keyValueStore()).withPartition(task.taskId().partition()));
                if (task.topicPartitions().stream().noneMatch(tp -> tp.topic().equals(topic) == store.equals("here"))) continue;
                say("  일감 %s  %s", task.taskId(), dump(part));
            }
            say("  브로커에 생긴 토픽 %s", made(app));
        }
    }
}
