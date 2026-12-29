package ch10;

import static lab.Lab.*;

import java.util.*;
import java.util.function.BiFunction;

/** 일어날 수 있는 사건을 모든 순서로 돌려 보고, "한 대에 주인 한 명"이 깨지는 가장 짧은 길을 찾아요. DB 없이 상태만 따져요. */
public class StateWalk {
    // R1과 R2의 상태, 자전거의 주인(0이면 없음)
    record World(String r1, String r2, int owner) {}

    // #region events
    static final List<String> EVENTS = List.of(
        "R1 해제 확인", "R1 확인 기한 지남", "R1 자동 확인 포기", "R1 상담원이 미사용 확인",
        "R1 반납 요청", "R1 잠김 확인", "U2가 확보 요청");
    // #endregion

    // #region loose
    /** 도착한 소식을 그대로 적는 규칙 */
    static World loose(World w, String e) {
        return switch (e) {
            case "R1 해제 확인" -> new World("ACTIVE", w.r2, 1);   // 확인이 왔으니 이용 중
            case "R1 확인 기한 지남" -> w.r1.equals("HELD")
                ? new World("CANCELLED", w.r2, 0) : w;            // 답이 없으니 취소
            default -> strict(w, e);
        };
    }
    // #endregion
    // #region strict
    /** 지금 상태에서 갈 수 있을 때만 옮기는 규칙 */
    static World strict(World w, String e) {
        return switch (e) {
            case "R1 해제 확인"          -> go(w, "ACTIVE", "HELD", "UNKNOWN", "REVIEW");
            case "R1 확인 기한 지남"      -> go(w, "UNKNOWN", "HELD");
            case "R1 자동 확인 포기"      -> go(w, "REVIEW", "UNKNOWN");
            case "R1 상담원이 미사용 확인" -> free(go(w, "CANCELLED", "REVIEW"), w);
            case "R1 반납 요청"          -> go(w, "RETURN_PENDING", "ACTIVE");
            case "R1 잠김 확인"          -> free(go(w, "RETURNED", "RETURN_PENDING"), w);
            default -> w.owner == 0 && w.r2.equals("없음") ? new World(w.r1, "HELD", 2) : w;
        };
    }
    static World go(World w, String to, String... from) { return Set.of(from).contains(w.r1) ? new World(to, w.r2, w.owner) : w; }
    static World free(World after, World before) { return after == before ? before : new World(after.r1, after.r2, 0); }
    // #endregion

    static final Set<String> LIVE = Set.of("HELD", "UNKNOWN", "REVIEW", "ACTIVE", "RETURN_PENDING");
    static boolean twoOwners(World w) { return LIVE.contains(w.r1) && LIVE.contains(w.r2); }

    static void walk(String name, BiFunction<World, String, World> rule) {
        var start = new World("HELD", "없음", 1);
        var from = new LinkedHashMap<World, List<String>>(); from.put(start, List.of());
        var todo = new ArrayDeque<>(List.of(start)); int tried = 0; List<String> bad = null;
        while (!todo.isEmpty()) {
            var w = todo.poll();
            for (var e : EVENTS) {
                var next = rule.apply(w, e); tried++;
                if (from.containsKey(next)) continue;
                var path = new ArrayList<>(from.get(w)); path.add(e); from.put(next, path); todo.add(next);
                if (bad == null && twoOwners(next)) bad = path;
            }
        }
        say("[%s] 만들 수 있는 상태 %d가지, 따져 본 이동 %d번", name, from.size(), tried);
        if (bad == null) { say("  주인이 둘인 상태 없음"); return; }
        say("  주인이 둘인 상태 %d가지. 가장 짧은 길:", from.keySet().stream().filter(StateWalk::twoOwners).count());
        for (var e : bad) say("    → %s", e);
    }

    public static void main(String[] a) { walk("소식을 그대로 적기", StateWalk::loose); walk("갈 수 있을 때만 옮기기", StateWalk::strict); }
}
