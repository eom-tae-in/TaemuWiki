package ch11;

import static kit.Kit.*;

import java.util.Map;

/** 두 지자체가 같은 숫자를 다른 뜻으로 써요. 우리 말로 옮기는 자리 하나를 둬요. */
public class CityCodes {
    enum Region { OPEN, PAUSED, UNKNOWN }

    //#region translate
    /** 지자체마다 따로 적은 번역표. 표에 없는 코드는 모르는 거예요. */
    static final Map<String, Map<String, Region>> WORDS = Map.of(
            "A", Map.of("0", Region.OPEN, "1", Region.PAUSED),
            "B", Map.of("0", Region.PAUSED, "1", Region.OPEN));

    static Region translate(String tenant, String code) {
        var words = WORDS.getOrDefault(tenant, Map.of());
        return words.getOrDefault(code, Region.UNKNOWN);
    }

    /** 모를 때 할 일은 묻는 쪽마다 달라요. */
    static String onMap(Region r) {
        return switch (r) {
            case OPEN -> "표시"; case PAUSED -> "흐리게";
            case UNKNOWN -> "표시 + 확인 중";
        };
    }
    static String onApproval(Region r) {
        return r == Region.OPEN ? "승인 진행" : "거절";
    }
    //#endregion

    /** A의 코드표를 모두에게 쓴 첫 구현. */
    static String naive(String code) { return code.equals("1") ? "거절" : "승인 진행"; }

    public static void main(String[] args) {
        int[] w = {25, 21, 10, 16};
        row(w, "받은 것", "숫자를 그대로 쓰면", "우리 말", "지도", "대여 승인");
        String[][] in = {{"A", "0", "운영"}, {"A", "1", "정지"}, {"B", "0", "정지"}, {"B", "1", "운영"}, {"B", "7", "새로 생긴 코드"}};
        for (var i : in) {
            var r = translate(i[0], i[1]); String n = naive(i[1]), right = onApproval(r);
            row(w, "%s의 %s(%s)".formatted(i[0], i[1], i[2]), n + (n.equals(right) ? "" : " 틀림"), r, onMap(r), right);
        }
    }
}
