package ch13;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.NewPartitions;
import org.apache.kafka.clients.producer.*;

/** C04: 파티션을 3개에서 6개로 늘리면 앞으로 보낼 것만 자리가 바뀌어요. */
public class GrowPartitions {
    public static void main(String[] args) throws Exception {
        String topic = topic("grow", 3);
        var keys = List.of("A:B17", "A:B18", "A:B19", "A:B20", "A:B21", "B:B17", "B:B18", "B:B19");
        var before = new LinkedHashMap<String, Integer>(); var after = new LinkedHashMap<String, Integer>();
        try (var producer = producer(); var admin = admin()) {
            for (String k : keys) before.put(k, send(producer, topic, null, k, "8 대여 중").partition());
            // #region grow
            admin.createPartitions(Map.of(topic, NewPartitions.increaseTo(6))).all().get();
            // #endregion
        }
        await(20, "파티션 6개", () -> { try (var a = admin()) { return a.describeTopics(List.of(topic)).allTopicNames().get(5, TimeUnit.SECONDS).get(topic).partitions().size() == 6; } });
        try (var producer = producer()) { for (String k : keys) after.put(k, send(producer, topic, null, k, "9 반납됨").partition()); }
        for (String k : keys) say("%s  늘리기 전 %d번, 늘린 뒤 %d번%s", k, before.get(k), after.get(k), before.get(k).equals(after.get(k)) ? "" : "  ← 바뀜");
        long left = all(topic).stream().filter(r -> r.value().startsWith("8") && r.partition() == before.get(r.key())).count();
        say("먼저 보낸 %d건 중 제자리에 그대로인 것 %d건", keys.size(), left);
        // 뒤 파티션을 맡은 소비자가 먼저 읽으면 순서가 뒤집혀 보여요
        String moved = keys.stream().filter(k -> !before.get(k).equals(after.get(k))).findFirst().orElseThrow();
        try (var c = consumer(null)) {
            var seen = new ArrayList<String>();
            for (int p : new int[] {after.get(moved), before.get(moved)}) {
                var tp = new org.apache.kafka.common.TopicPartition(topic, p); c.assign(List.of(tp)); c.seekToBeginning(List.of(tp));
                take(c, (int) end(topic, p)).stream().filter(r -> r.key().equals(moved)).forEach(r -> seen.add(r.value()));
            }
            say("%s를 새 파티션부터 읽으면 %s", moved, seen);
        }
    }
}
