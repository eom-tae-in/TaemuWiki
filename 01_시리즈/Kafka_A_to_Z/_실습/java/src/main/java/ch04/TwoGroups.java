package ch04;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;

/** A04: 보상 그룹은 한 건, 통계 그룹은 세 건을 끝내고, 두 위치를 Admin으로 따로 물어요. */
public class TwoGroups {
    public static void main(String[] args) throws Exception {
        String topic = topic("two-groups", 1), reward = group("reward"), stats = group("stats");
        try (var p = producer()) {
            for (String value : List.of("E1,200", "E2,200", "E1,900")) send(p, topic, 0, "A:R1", value);
        }
        say("시작  처음 %d, 끝 %d", start(topic, 0), end(topic, 0));
        long before = size(topic, 0);
        // #region work
        work("보상", reward, topic, 1);     // 한 건만 끝내고 자리를 적어요
        work("통계", stats, topic, 3);      // 세 건을 모두 끝내요
        // #endregion
        say("저장한 위치  보상 %d, 통계 %d", saved(reward, topic, 0), saved(stats, topic, 0));
        say("파티션      처음 %d, 끝 %d, 디스크 %d바이트(읽기 전 %d바이트)", start(topic, 0), end(topic, 0), size(topic, 0), before);
    }

    // #region group
    static void work(String name, String group, String topic, int count) {
        try (var c = consumer(group, "max.poll.records", 1)) {
            c.subscribe(List.of(topic));
            for (var r : take(c, count)) {
                say("%s  오프셋 %d  %s", name, r.offset(), r.value());
                var next = new OffsetAndMetadata(r.offset() + 1);      // 다음에 읽을 번호
                c.commitSync(Map.of(new TopicPartition(topic, 0), next));
            }
        }
    }
    // #endregion
}
