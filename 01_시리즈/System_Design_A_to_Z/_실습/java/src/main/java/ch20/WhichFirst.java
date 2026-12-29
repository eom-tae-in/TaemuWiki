package ch20;

import static lab.Lab.*;

import java.util.*;

/** 자물쇠 하나의 사건들을 네 가지 기준으로 줄 세워요. 진짜 순서는 실험을 만든 우리만 알아요. */
public class WhichFirst {
    // #region event
    /** boot는 자물쇠가 켜진 횟수, seq는 켜진 뒤 몇 번째 사건인지예요. */
    record Event(String what, int boot, int seq, long deviceClock, long arrived) {}
    // #endregion
    public static void main(String[] a) {
        // 진짜 순서대로 적었어요. 셋째 사건 뒤에 배터리를 갈아 장치 시계가 0으로 돌아갔고, 통신이 끊겼다가 뒤섞여 도착했어요
        var truth = List.of(new Event("열림", 1, 1, 1000, 1001), new Event("잠김", 1, 2, 1300, 1950), new Event("열림", 1, 3, 1400, 1400),
                            new Event("잠김", 2, 1, 5, 1900), new Event("열림", 2, 2, 60, 1990), new Event("잠김", 2, 3, 300, 1970));
        // #region sort
        sorted("서버에 도착한 시각", truth, Comparator.comparingLong(Event::arrived));
        sorted("장치의 시계", truth, Comparator.comparingLong(Event::deviceClock));
        sorted("장치가 매긴 번호만", truth, Comparator.comparingInt(Event::seq));
        sorted("켜진 횟수, 그다음 번호", truth,
               Comparator.comparingInt(Event::boot).thenComparingInt(Event::seq));
        // #endregion
        long wall = 1_000_000, steady = 0;                       // 벽시계가 3초 뒤로 맞춰지는 순간을 사이에 두고 2초짜리 일을 재요
        long w0 = wall, s0 = steady; wall += 2000; steady += 2000; wall -= 3000;
        say("%n2초 걸린 일을 재면: 벽시계 %+.1f초, 단조 시계 %+.1f초", (wall - w0) / 1000.0, (steady - s0) / 1000.0);
    }
    static void sorted(String by, List<Event> truth, Comparator<Event> order) {
        var line = truth.stream().sorted(order).toList(); int right = 0;
        for (int i = 0; i < truth.size(); i++) if (line.get(i) == truth.get(i)) right++;
        say("%-20s 제자리 %d/%d, 마지막 상태 %s", by, right, truth.size(), line.getLast().what());
    }
}
