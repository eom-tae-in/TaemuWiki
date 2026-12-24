package ch47;

import static lab.Lab.*;
import static lab.Sites.*;

import java.time.Duration;
import java.util.*;
import lab.*;

/** 옮겨 가는 동안 옛 쪽 앱을 끄지 않았어요. 두 곳이 같은 사건을 처리할 때, 원장이 하나인지 둘인지가 결과를 갈라요. */
public class TwoLedgers {
    static void work(String site, String topic, String group, Pg ledger) throws Exception {
        try (var c = consumerAt(site, group)) {
            c.subscribe(List.of(topic));
            for (var r : take(c, 10)) Rewards.apply(ledger, Rewards.Event.of(r));
        }
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("both", 1);
        try (var p = producer(); var shared = new Pg("shared", "rewards"); var seoul = new Pg("main", "rewards"); var busan = new Pg("dr", "rewards")) {
            for (int i = 1; i <= 10; i++) send(p, topic, 0, "A:R" + i, "E" + i + ",200");
            await(60, "베끼기", () -> endAt(DR, topic) == 10);
            // #region both
            work(MAIN, topic, group("a"), shared);   work(DR, topic, group("a"), shared);    // 원장 하나를 함께
            work(MAIN, topic, group("b"), seoul);    work(DR, topic, group("b"), busan);     // 원장이 곳마다 따로
            // #endregion
            say("반납 10건, 지급해야 할 점수 2,000점");
            say("  원장 하나를 함께 씀    지급 %d건, %,d점", shared.number("SELECT count(*) FROM payout"), shared.number("SELECT sum(points) FROM payout"));
            long n = seoul.number("SELECT count(*) FROM payout") + busan.number("SELECT count(*) FROM payout");
            say("  원장이 곳마다 따로     지급 %d건, %,d점 → 점수를 두 번 줬어요", n, n * 200);
        }
    }
}
