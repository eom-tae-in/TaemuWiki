package ch31;

import static kit.Kit.*;

import java.time.Instant;
import tools.jackson.databind.json.JsonMapper;

/** 5월 1일부터 지정 대여소(S1)에 반납해야 300점이에요. 옛·새 보내는 쪽과 받는 쪽을 모두 짝지어요. */
public class FourPairs {
    static final Instant FROM = Instant.parse("2026-04-30T15:00:00Z"); static final JsonMapper json = JsonMapper.shared();
    record Fact(String id, String at, String station) { }

    //#region producers
    static String oldSender(Fact f) {
        return "{\"rentalId\":\"%s\",\"returnedAt\":\"%s\"}"
                .formatted(f.id(), f.at());
    }
    static String newSender(Fact f) {
        return "{\"rentalId\":\"%s\",\"returnedAt\":\"%s\",\"stationId\":\"%s\"}"
                .formatted(f.id(), f.at(), f.station());
    }
    //#endregion
    //#region consumers
    record V1(String rentalId, Instant returnedAt) { }
    record V2(String rentalId, Instant returnedAt, String stationId) { }

    static String oldReader(String m) {          // 대여소 조건을 몰라요
        json.readValue(m, V1.class);
        return "300점";
    }
    static String newReader(String m) {
        var e = json.readValue(m, V2.class);
        if (e.returnedAt().isBefore(FROM)) return "300점";    // 그때의 규칙
        if (e.stationId() == null) return "보류";             // 지어내지 않아요
        return e.stationId().equals("S1") ? "300점" : "0점";
    }
    //#endregion

    public static void main(String[] args) {
        var facts = new Fact[]{new Fact("R1", "2026-04-30T14:00:00Z", "S2"), new Fact("R2", "2026-05-01T01:00:00Z", "S1"), new Fact("R3", "2026-05-01T01:00:00Z", "S2")};
        int[] w = {22, 8, 16, 16, 16}; row(w, "보낸 쪽 → 받는 쪽", "구조", "4월, S2", "5월, S1", "5월, S2"); row(w, "업무가 원하는 답", "", "300점", "300점", "0점");
        String[] want = {"300점", "300점", "0점"};
        for (int p = 0; p < 2; p++) for (int c = 0; c < 2; c++) {
            var cell = new String[3]; boolean read = true;
            for (int i = 0; i < 3; i++) { String m = p == 0 ? oldSender(facts[i]) : newSender(facts[i]); final int cc = c; String got = attempt(() -> cc == 0 ? oldReader(m) : newReader(m)); read &= !got.startsWith("실패"); cell[i] = got + (got.equals(want[i]) ? "" : got.equals("보류") ? "" : " 틀림"); }
            row(w, (p == 0 ? "옛" : "새") + " → " + (c == 0 ? "옛" : "새"), read ? "읽힘" : "오류", cell[0], cell[1], cell[2]);
        }
    }
}
