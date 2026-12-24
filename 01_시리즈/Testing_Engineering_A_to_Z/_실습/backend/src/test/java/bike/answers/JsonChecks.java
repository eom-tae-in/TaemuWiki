package bike.answers;

import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.*;

/** 연습문제 17. 응답의 결함 셋을 네 검사가 잡는지 표로 찍어요. */
class JsonChecks {
    static final String RIGHT = "{\"couponId\":\"C1\",\"won\":3000,\"expiresAt\":\"2026-05-25T00:00:00+09:00\"}";
    @Test void table() {
        String[][] answers = {{"맞는 응답", RIGHT}, {"금액이 글자", RIGHT.replace("3000", "\"3000\"")},
                {"만료일이 빠짐", "{\"couponId\":\"C1\",\"won\":3000}"}, {"전화번호가 섞임", RIGHT.replace("{\"c", "{\"phone\":\"010-0000-0000\",\"c")}};
        for (String[] a : answers) {
            var doc = com.jayway.jsonpath.JsonPath.parse(a[1]);
            boolean exists = true;
            for (String f : new String[]{"couponId", "won", "expiresAt"}) try { doc.read("$." + f); } catch (Exception e) { exists = false; }
            System.out.printf("  %s: 필드 있음=%s, 느슨한 비교=%s, 엄격한 비교=%s%n", a[0], exists, same(a[1], JSONCompareMode.LENIENT), same(a[1], JSONCompareMode.STRICT));
        }
    }
    static boolean same(String actual, JSONCompareMode mode) {
        try { return JSONCompare.compareJSON(RIGHT, actual, mode).passed(); } catch (org.json.JSONException e) { throw new IllegalStateException(e); }
    }
}
