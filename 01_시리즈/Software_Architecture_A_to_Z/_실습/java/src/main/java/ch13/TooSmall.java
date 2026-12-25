package ch13;

import static kit.Kit.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** 함께 지켜야 할 규칙까지 나눠 버린 판. "반납됐으면 종료 시각이 있다"를 두 번에 나눠 저장했어요. */
public class TooSmall {
    static Map<String, String> status = new HashMap<>(Map.of("R1", "ACTIVE"));
    static Map<String, Instant> endTime = new HashMap<>();

    static void saveStatus(String id) { status.put(id, "RETURNED"); }
    static void saveEndTime(String id, Instant at, boolean stop) { if (stop) throw new IllegalStateException("서버가 멈춤"); endTime.put(id, at); }

    //#region rental
    /** 상태와 종료 시각은 한 루트가 함께 바꿔요. 반쪽 상태를 만들 방법이 없어요. */
    record Rental(String id, Instant closedAt) {
        boolean returned() { return closedAt != null; }          // 상태를 따로 저장하지 않아요
        Rental close(Instant at) {
            if (returned() && !closedAt.equals(at))
                throw new IllegalStateException("이미 다른 시각에 닫힘");
            return new Rental(id, at);
        }
    }
    //#endregion

    public static void main(String[] args) {
        var at = Instant.parse("2026-03-31T14:59:59.999Z");
        saveStatus("R1"); say("상태만 저장한 뒤: %s", attempt(() -> { saveEndTime("R1", at, true); return "저장"; }));
        say("보상이 읽은 것: 상태 %s, 종료 시각 %s → 어느 정책인지 정할 수 없어요", status.get("R1"), endTime.get("R1"));
        var r = new Rental("R1", null); r = r.close(at);
        say("한 루트로 닫으면: 반납 %s, 종료 시각 %s", r.returned(), r.closedAt());
    }
}
