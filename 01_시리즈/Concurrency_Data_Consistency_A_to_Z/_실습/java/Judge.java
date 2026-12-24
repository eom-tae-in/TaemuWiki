import java.util.*;

/** 실행 기록을 보고, 한 번에 하나씩 실행했을 때도 나올 수 있는 결과인지 판정해요. */
public class Judge {
    // #region op
    /** who가 from에 시작해 to에 끝낸 일. effect는 본 것이 맞으면 true예요. */
    record Op(String who, int from, int to, String saw, Effect effect) {}
    interface Effect { boolean run(Map<String, Integer> data); }
    // #endregion

    // #region search
    /** 가능한 순서를 하나 찾아요. realTime이면 "먼저 끝난 일이 앞"이라는 조건도 지켜요. */
    static List<String> order(List<Op> left, Map<String, Integer> data,
                              boolean realTime) {
        if (left.isEmpty()) return new ArrayList<>();
        for (Op next : left) {
            boolean cutsInLine = left.stream()
                    .anyMatch(o -> o.to() < next.from());         // 먼저 끝난 일이 남았나?
            if (realTime && cutsInLine) continue;
            var copy = new HashMap<>(data);
            if (!next.effect().run(copy)) continue;               // 본 것과 안 맞아요
            var rest = new ArrayList<>(left);
            rest.remove(next);
            var found = order(rest, copy, realTime);
            if (found != null) { found.addFirst(next.who()); return found; }
        }
        return null;                                              // 가능한 순서가 없어요
    }
    // #endregion

    // 자전거: free 1은 사용 가능, 0은 사용 불가
    static Op take(String who, int from, int to, boolean won) {
        return new Op(who, from, to, won ? "성공" : "거절", d -> {
            boolean ok = d.get("free") == 1;
            if (ok) d.put("free", 0);
            return ok == won;
        });
    }
    static Op look(String who, int from, int to, int seen) {
        return new Op(who, from, to, seen == 1 ? "가능" : "불가", d -> d.get("free") == seen);
    }
    /** 열린 대여소를 세어 보고(seen) 둘 이상이면 하나를 닫는 묶음 작업 */
    static Op close(String who, int from, int to, String station, int seen) {
        return new Op(who, from, to, seen + "곳 열림", d -> {
            if (d.get("S1") + d.get("S2") != seen) return false;
            if (seen >= 2) d.put(station, 0);
            return true;
        });
    }

    static void judge(String name, Map<String, Integer> start, Op... ops) {
        var strict = order(List.of(ops), start, true);
        var loose = order(List.of(ops), start, false);
        System.out.printf("%s%n   실제 시간을 지키는 순서: %s%n   시간을 따지지 않는 순서: %s%n", name, show(strict), show(loose));
    }
    static String show(List<String> o) { return o == null ? "없음" : String.join(" → ", o); }

    public static void main(String[] args) {
        var free = Map.of("free", 1);
        // #region cases
        judge("한 명 성공, 한 명 거절", free,
                take("A대여", 0, 3, true), take("B대여", 1, 4, false));
        judge("두 명 모두 성공", free,
                take("A대여", 0, 3, true), take("B대여", 1, 4, true));
        judge("대여가 끝난 뒤에 '가능'을 봄", free,
                take("A대여", 0, 2, true), look("B조회", 3, 4, 1));
        judge("대여와 겹친 조회가 '가능'을 봄", free,
                take("A대여", 0, 4, true), look("B조회", 1, 2, 1));
        judge("대여 중에 '불가'를 본 다음 '가능'을 봄", free,
                take("A대여", 0, 5, true), look("B조회", 1, 2, 0), look("C조회", 3, 4, 1));
        judge("둘 다 '두 곳 열림'을 보고 하나씩 닫음", Map.of("S1", 1, "S2", 1),
                close("A닫기", 0, 3, "S1", 2), close("B닫기", 1, 4, "S2", 2));
        // #endregion
        System.out.println("[연습문제]");
        judge("자전거가 내내 비어 있는데 A가 거절됨", free,
                take("A대여", 0, 2, false), look("B조회", 3, 4, 1));
        judge("A가 거절되고 겹친 B가 성공, 그 뒤 '불가'를 봄", free,
                take("A대여", 0, 3, false), take("B대여", 1, 4, true), look("C조회", 5, 6, 0));
    }
}
