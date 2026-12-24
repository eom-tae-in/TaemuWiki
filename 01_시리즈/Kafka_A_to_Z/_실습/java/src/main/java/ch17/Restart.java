package ch17;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** A05: 저장한 위치가 있는 그룹, 새 그룹, seek으로 옮긴 소비자가 저마다 어디서 시작하는지 봐요. */
public class Restart {
    public static void main(String[] args) throws Exception {
        String topic = topic("restart", 1), reward = group("reward");
        var tp = new TopicPartition(topic, 0);
        try (var p = producer()) {
            for (String v : List.of("E1,200", "E2,200", "E1,900")) send(p, topic, 0, "A:R1", v);
            try (var c = consumer(reward, "max.poll.records", 1)) {                 // 보상 그룹은 한 건만 끝내고 꺼졌어요
                c.assign(List.of(tp)); take(c, 1); c.commitSync();
            }
            for (String[] who : new String[][] {{"보상 그룹(저장한 위치 1)", reward, "earliest"}, {"보상 그룹(저장한 위치 1)", reward, "latest"}, {"새 그룹", group("new"), "earliest"}}) {
                try (var c = consumer(who[1], "auto.offset.reset", who[2])) {
                    c.assign(List.of(tp));
                    say("%s, %s → %d번부터, 받은 번호 %s", who[0], who[2], c.position(tp), numbers(during(c, 700)));
                }
            }
            try (var c = consumer(group("new"), "auto.offset.reset", "latest")) {
                c.assign(List.of(tp));
                say("새 그룹, latest → %d번부터, 받은 번호 %s", c.position(tp), numbers(during(c, 700)));
                send(p, topic, 0, "A:R2", "E3,200");
                say("  이제 새 반납을 보내면 → 받은 번호 %s", numbers(take(c, 1)));
            }
            try (var c = consumer(group("new"), "auto.offset.reset", "none")) {
                c.assign(List.of(tp)); c.position(tp);
            } catch (NoOffsetForPartitionException e) { say("새 그룹, none → %s로 멈춤", e.getClass().getSimpleName()); }
        }
        // #region seek
        try (var c = consumer(reward)) {
            c.assign(List.of(tp));
            c.seek(tp, 0);                       // 이 소비자의 책갈피만 옮겨요
            take(c, 4);
        }                                        // 커밋하지 않고 닫았어요
        // #endregion
        say("보상 그룹에서 seek(0)으로 모두 다시 읽고, 커밋 없이 닫음 → 저장한 위치 %d", saved(reward, topic, 0));
    }

    static List<Long> numbers(List<ConsumerRecord<String, String>> records) { return records.stream().map(ConsumerRecord::offset).toList(); }
}
