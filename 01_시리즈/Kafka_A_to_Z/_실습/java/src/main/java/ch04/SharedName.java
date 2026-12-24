package ch04;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.KafkaConsumer;

/** 통계 서비스가 보상 서비스의 설정을 베꼈어요. group.id까지 같으면 반납을 나눠 가져요. */
public class SharedName {
    public static void main(String[] args) throws Exception {
        String copied = group("reward");
        run("group.id가 같을 때", copied, copied);
        run("group.id를 나눴을 때", group("reward"), group("stats"));
    }

    static void run(String title, String rewardGroup, String statsGroup) throws Exception {
        String topic = topic("shared-name", 2);
        try (var reward = consumer(rewardGroup); var stats = consumer(statsGroup); var p = producer()) {
            // #region two
            reward.subscribe(List.of(topic));
            stats.subscribe(List.of(topic));
            // #endregion
            int each = rewardGroup.equals(statsGroup) ? 1 : 2;       // 맡을 파티션 수가 정해질 때까지
            await(20, "할당", () -> { reward.poll(Duration.ofMillis(50)); stats.poll(Duration.ofMillis(50));
                return reward.assignment().size() == each && stats.assignment().size() == each; });
            for (int i = 1; i <= 6; i++) send(p, topic, i % 2, "A:R" + i, "E" + i);
            say("[%s]", title);
            say("보상 서비스가 받은 반납  %s", names(reward, stats));
            say("통계 서비스가 받은 반납  %s", rest);
        }
    }

    static List<String> rest;
    static List<String> names(KafkaConsumer<String, String> a, KafkaConsumer<String, String> b) {
        var gotA = new TreeSet<String>(); var gotB = new TreeSet<String>();
        for (int i = 0; i < 20; i++) {
            for (var r : a.poll(Duration.ofMillis(50))) gotA.add(r.value());
            for (var r : b.poll(Duration.ofMillis(50))) gotB.add(r.value());
        }
        rest = List.copyOf(gotB);
        return List.copyOf(gotA);
    }
}
