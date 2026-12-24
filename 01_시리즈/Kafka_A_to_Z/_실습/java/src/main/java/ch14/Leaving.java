package ch14;

import static lab.Lab.*;

import java.util.*;
import lab.Crew;

/** 한 명이 인사하고 나갈 때, 인사 없이 사라질 때, 고정 이름으로 잠깐 다시 시작할 때를 견줘요. 세션 만료는 6초로 줄였어요. */
public class Leaving {
    public static void main(String[] args) throws Exception {
        String which = args.length == 0 ? "all" : args[0];
        if (!which.equals("static")) { run("인사하고 나감", false, false); run("인사 없이 사라짐", true, false); }
        if (!which.equals("dynamic")) run("고정 이름으로 2초 만에 돌아옴", true, true);
    }

    static void run(String name, boolean silent, boolean fixed) throws Exception {
        String topic = topic("leaving", 4);
        // #region settings
        Object[] settings = {"group.protocol", "classic", "session.timeout.ms", 6000, "heartbeat.interval.ms", 1000};
        // #endregion
        try (var crew = new Crew(topic, group("leaving"), (who, r) -> {}, settings)) {
            // #region fixed
            Object[] a = {"group.instance.id", "reward-1"};
            Object[] b = {"group.instance.id", "reward-2"};
            // #endregion
            if (!fixed) a = b = new Object[0];                  // 고정 이름을 쓰지 않는 두 경우
            var first = crew.join("A", a); var second = crew.join("B", b);
            crew.settle(2, 4);
            var before = new TreeSet<>(second.holds); first.taken = 0; first.diary.clear();
            long t0 = System.nanoTime();
            if (silent) second.vanish(); else second.leave();
            if (fixed) {
                Thread.sleep(2000);
                var again = crew.join("B 다시", b);
                await(30, "다시 자리 잡기", () -> !again.holds.isEmpty());
                Thread.sleep(500);
                say("%s → %.1f초 뒤 %s를 맡음(전 %s), A의 변화 %s", name, (System.nanoTime() - t0) / 1e9 - 0.5, again.holds, before, first.diary.isEmpty() ? "없음" : first.diary);
            } else {
                await(60, "A가 모두 맡기", () -> first.holds.size() == 4);
                say("%s → B의 파티션 %s를 A가 이어받기까지 %.1f초", name, before, (System.nanoTime() - t0) / 1e9);
            }
        }
    }
}
