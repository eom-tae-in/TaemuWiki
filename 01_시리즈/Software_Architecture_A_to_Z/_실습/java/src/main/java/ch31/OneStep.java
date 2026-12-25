package ch31;

import static kit.Kit.*;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** closedAt을 returnedAt으로 바꾸는 두 가지 차례. 단계마다 함께 살아 있는 모든 짝을 읽혀 봐요. */
public class OneStep {
    //#region versions
    static final Map<String, Map<String, String>> SENDERS = Map.of(
            "옛 이름만", Map.of("closedAt", "T"),
            "둘 다", Map.of("closedAt", "T", "returnedAt", "T"),
            "새 이름만", Map.of("returnedAt", "T"));

    interface Reader extends Function<Map<String, String>, String> { }

    static final Map<String, Reader> READERS = Map.of(
            "옛 이름만", m -> m.get("closedAt"),
            "새것 없으면 옛것", m -> m.getOrDefault("returnedAt", m.get("closedAt")),
            "새 이름만", m -> m.get("returnedAt"));
    //#endregion

    /** 그 단계에 떠 있는 보낸 쪽(큐에 남은 옛 메시지 포함)과 읽는 쪽. */
    record Step(String what, List<String> senders, List<String> readers) { }

    static void run(String title, List<Step> steps) {
        say("[" + title + "]"); int[] w = {44, 12};
        for (var s : steps) {
            int bad = 0, all = 0;
            for (String a : s.senders()) for (String b : s.readers()) { all++; if (READERS.get(b).apply(SENDERS.get(a)) == null) bad++; }
            row(w, "  " + s.what(), bad == 0 ? "모두 읽힘" : all + "짝 가운데 " + bad + "짝이 못 읽음");
        }
    }

    public static void main(String[] args) {
        run("한 번에 바꾸기", List.of(new Step("보내는 쪽 배포", List.of("옛 이름만", "새 이름만"), List.of("옛 이름만")), new Step("읽는 쪽 배포 중", List.of("옛 이름만", "새 이름만"), List.of("옛 이름만", "새 이름만")), new Step("모두 배포됨, 큐에 옛 메시지", List.of("옛 이름만", "새 이름만"), List.of("새 이름만"))));
        say("");
        run("넓혔다가 좁히기", List.of(new Step("보내는 쪽이 둘 다 보냄", List.of("옛 이름만", "둘 다"), List.of("옛 이름만")), new Step("읽는 쪽이 새것 없으면 옛것을 읽음", List.of("옛 이름만", "둘 다"), List.of("옛 이름만", "새것 없으면 옛것")), new Step("옛 읽는 쪽이 모두 없어짐", List.of("옛 이름만", "둘 다"), List.of("새것 없으면 옛것")), new Step("보내는 쪽이 새 이름만 보냄", List.of("옛 이름만", "둘 다", "새 이름만"), List.of("새것 없으면 옛것")), new Step("옛 메시지가 다 비워진 뒤 읽는 쪽 정리", List.of("새 이름만"), List.of("새것 없으면 옛것", "새 이름만"))));
        say("");
        run("좁히기를 서두르면", List.of(new Step("큐에 옛 메시지가 남았는데 읽는 쪽 정리", List.of("옛 이름만", "둘 다", "새 이름만"), List.of("새 이름만"))));
    }
}
