package ch12;

import static lab.Lab.*;

import java.util.*;
import lab.Crew;

/** 반납 12건을 보상 그룹(두 명)과 통계 그룹(한 명)이 받아요. 그룹 안에서는 나누고, 그룹 사이에서는 각자 모두 받아요. */
public class WhoGets {
    public static void main(String[] args) throws Exception {
        String topic = topic("who-gets", 3);
        try (var producer = producer()) { for (int i = 1; i <= 12; i++) send(producer, topic, i % 3, "A:R" + i, "E" + i); }
        // #region crew
        var reward = new Crew(topic, group("reward"), (who, record) -> {});
        reward.join("보상1"); reward.join("보상2");
        var stats = new Crew(topic, group("stats"), (who, record) -> {});
        stats.join("통계1");
        // #endregion
        reward.settle(2, 3); stats.settle(1, 3);
        await(20, "모두 받기", () -> sum(reward) == 12 && sum(stats) == 12);
        for (var crew : List.of(reward, stats)) for (var m : crew.members) say("%s  파티션 %s, 받은 반납 %d건", m.name, m.holds, m.got);
        say("보낸 반납 12건, 전달된 횟수 %d", sum(reward) + sum(stats));
        reward.close(); stats.close();
    }
    static int sum(Crew c) { return c.members.stream().mapToInt(m -> m.got).sum(); }
}
