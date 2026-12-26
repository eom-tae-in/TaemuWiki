package ch25;

import static kit.Kit.*;

import java.time.LocalTime;
import java.util.*;

/** 같은 요청 여덟 개를 역할, 속성, 관계로 각각 판단해 봐요. 바깥 도구 없이 규칙의 모양만 견줘요. */
public class ThreeModels {
    // #region facts
    /** 요청 하나. 자전거의 지역과 시각은 서버가 아는 사실로 채워요. */
    record Ask(String who, String action, String bike, LocalTime at) { }

    static final Map<String, String> ROLE = Map.of(          // 사람 → 역할
            "u1", "RIDER", "m1", "MANAGER", "d1", "DRIVER", "d2", "DRIVER");
    static final Map<String, String> HOME = Map.of(          // 사람 → 담당 지역
            "u1", "A", "m1", "A", "d1", "A", "d2", "A");
    static final Map<String, String> AREA = Map.of(          // 자전거 → 지역
            "B17", "A", "B28", "A", "B93", "B");
    static final Set<List<String>> LINK = Set.of(            // 누가, 무슨 사이, 무엇
            List.of("u1", "빌림", "B17"),
            List.of("d1", "수거 배정", "팀1"), List.of("팀1", "수거 대상", "B28"));
    // #endregion

    // #region models
    /** 역할: 표 한 장. 누구의 자전거인지, 몇 시인지는 물을 수 없어요. */
    static boolean byRole(Ask a) {
        return Map.of("RIDER", Set.of("보기", "반납"),
                      "MANAGER", Set.of("보기"),
                      "DRIVER", Set.of("보기", "수거"))
                .get(ROLE.get(a.who())).contains(a.action());
    }

    /** 속성: 역할에 지역과 시각을 더해 조건식으로 물어요. */
    static boolean byAttribute(Ask a) {
        boolean sameArea = HOME.get(a.who()).equals(AREA.get(a.bike()));
        boolean dayShift = !a.at().isBefore(LocalTime.of(9, 0))
                && a.at().isBefore(LocalTime.of(18, 0));
        return byRole(a) && sameArea
                && (!a.action().equals("수거") || dayShift);
    }

    /** 관계: 이 사람에서 이 자전거까지 이어진 길이 있나요? */
    static boolean byRelation(Ask a) {
        return switch (a.action()) {
            case "반납" -> LINK.contains(List.of(a.who(), "빌림", a.bike()));
            case "수거" -> LINK.stream().anyMatch(l ->
                    l.get(0).equals(a.who()) && l.get(1).equals("수거 배정")
                    && LINK.contains(List.of(l.get(2), "수거 대상", a.bike())));
            default -> LINK.contains(List.of(a.who(), "빌림", a.bike()))
                    || !ROLE.get(a.who()).equals("RIDER")
                       && HOME.get(a.who()).equals(AREA.get(a.bike()));
        };
    }
    // #endregion

    // #region combine
    enum Say { 허용, 거절, 모름 }

    /** 거절이 하나라도 있으면 거절. 허용이 하나도 없으면 역시 거절. */
    static Say combine(List<Say> all) {
        if (all.contains(Say.거절)) return Say.거절;
        return all.contains(Say.허용) ? Say.허용 : Say.거절;
    }
    // #endregion

    public static void main(String[] args) {
        var noon = LocalTime.NOON; var night = LocalTime.of(23, 0);
        record Case(Ask ask, boolean right, String why) { }
        var cases = List.of(new Case(new Ask("u1", "반납", "B17", noon), true, "자기가 빌림"), new Case(new Ask("u1", "반납", "B28", noon), false, "남이 빌림"), new Case(new Ask("u1", "보기", "B93", noon), false, "다른 지역"),
                new Case(new Ask("m1", "보기", "B28", noon), true, "담당 지역"), new Case(new Ask("m1", "보기", "B93", noon), false, "다른 지역"),
                new Case(new Ask("d1", "수거", "B28", noon), true, "배정된 팀"), new Case(new Ask("d2", "수거", "B28", noon), false, "배정 안 됨"), new Case(new Ask("d1", "수거", "B28", night), false, "근무 시간 밖"));
        int[] w = {28, 14, 8, 11, 11, 11}; row(w, "요청", "까닭", "바른 답", "역할", "속성", "관계"); int[] bad = new int[3];
        for (var c : cases) {
            var a = c.ask(); boolean[] r = {byRole(a), byAttribute(a), byRelation(a)}; for (int i = 0; i < 3; i++) if (r[i] != c.right()) bad[i]++;
            row(w, a.who() + " " + a.bike() + " " + a.action() + (a.at().equals(night) ? " (23시)" : ""), c.why(), c.right() ? "됨" : "안 됨", mark(r[0], c.right()), mark(r[1], c.right()), mark(r[2], c.right()));
        }
        row(w, "틀린 줄", "", "", bad[0] + "줄", bad[1] + "줄", bad[2] + "줄");
        long both = cases.stream().filter(c -> (byAttribute(c.ask()) && byRelation(c.ask())) != c.right()).count(); say("속성과 관계를 함께(둘 다 됨일 때만): 틀린 줄 %d줄", both);

        say(""); int[] v = {52, 10}; row(v, "규칙들이 한 말", "모은 답");
        for (var all : List.of(List.of(Say.허용, Say.모름), List.of(Say.허용, Say.거절), List.of(Say.모름, Say.모름))) row(v, "역할: " + all.get(0) + ", 정지된 지역 규칙: " + all.get(1), combine(all));

        say(""); int[] x = {52, 10}; row(x, "역할만으로 지역과 일을 나누면 필요한 역할", "수"); int jobs = 4;
        for (int areas : new int[]{1, 20, 200}) row(x, "지역 " + areas + "곳 × 일 " + jobs + "가지", areas * jobs + "개");
    }
    static String mark(boolean said, boolean right) { return (said ? "됨" : "안 됨") + (said == right ? "" : " (X)"); }
}
