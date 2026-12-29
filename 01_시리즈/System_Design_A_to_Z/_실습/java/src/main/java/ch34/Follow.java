package ch34;

import static lab.Lab.*;

import java.util.*;

/** 지휘자 없이 서로의 사건을 듣고 움직여요. 자물쇠 팀이 새 사건 "배터리 부족"을 더했는데 결제 팀은 몰랐어요. DB 없는 모델. */
public class Follow {
    // #region events
    static List<String> hear(String team, String event) {     // 사건을 듣고 새 사건을 알려요
        return switch (team + " ← " + event) {
            case "결제 ← 확보됨"      -> { approved++; yield List.of("승인됨"); }
            case "자물쇠 ← 승인됨"     -> List.of(open());       // 열림, 걸림, 배터리 부족
            case "결제 ← 걸림"        -> { released++; yield List.of(); }
            case "대여 ← 걸림", "대여 ← 배터리 부족" -> { cancelled++; yield List.of(); }
            default -> List.of();                             // 모르는 사건은 넘어가요
        };
    }
    // #endregion
    static int approved, released, cancelled, opened, ride;
    static String open() { if (ride <= 20) return "걸림"; if (ride <= 30) return "배터리 부족"; opened++; return "열림"; }

    // #region lead
    /** 지휘자는 한 대여의 다음 걸음을 혼자 정해요. 모르는 답이면 그 자리에 머물러요. */
    static String lead() {
        approved++;
        return switch (open()) {
            case "열림" -> "열림";
            case "걸림" -> { released++; cancelled++; yield "취소됨"; }
            default -> "승인됨";                               // 다음 걸음을 몰라요
        };
    }
    // #endregion
    static void reset() { approved = released = cancelled = opened = 0; }

    public static void main(String[] a) {
        for (ride = 1; ride <= 1000; ride++) { var queue = new ArrayDeque<>(List.of("확보됨"));
            while (!queue.isEmpty()) { String e = queue.poll(); for (String team : List.of("대여", "결제", "자물쇠")) queue.addAll(hear(team, e)); } }
        say("[서로 듣기] 열림 %d, 대여 취소 %d, 승인 %d, 승인 취소 %d", opened, cancelled, approved, released);
        say("  취소됐는데 승인이 남은 대여 %d건. 오류는 0건", approved - released - opened);
        reset(); var at = new TreeMap<String, Integer>();
        for (ride = 1; ride <= 1000; ride++) at.merge(lead(), 1, Integer::sum);
        say("[지휘자]    열림 %d, 대여 취소 %d, 승인 %d, 승인 취소 %d", opened, cancelled, approved, released);
        say("  대여마다 어디 있나: %s", at);
    }
}
