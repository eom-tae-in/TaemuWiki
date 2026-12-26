package ch13;

import static kit.Kit.*;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;

/** 실패를 무엇으로 세나요? 시계는 흉내 낸 것이고, 한 시간(3,600초) 동안의 시도를 넣어요. */
public class Throttle {
    // #region counter
    /** 이름 하나에 10분 동안 몇 번까지 틀려도 되는지 세요. */
    static final class Counter {
        final int limit; final Map<String, long[]> seen = new HashMap<>();
        Counter(int limit) { this.limit = limit; }

        boolean open(String key, long now) {
            long[] s = seen.get(key);
            return s == null || now - s[0] >= 600 || s[1] < limit;
        }
        void failed(String key, long now) {
            long[] s = seen.get(key);
            if (s == null || now - s[0] >= 600) seen.put(key, new long[]{now, 1});
            else s[1]++;
        }
    }
    // #endregion

    /** 규칙. 막히면 비밀번호를 확인하지도 않아요. */
    interface Policy { boolean open(String account, String from, boolean known, long now); void failed(String account, String from, boolean known, long now); }
    static Policy of(String name) {
        var byAccount = new Counter(5); var byFrom = new Counter(20); var stranger = new Counter(5); var friend = new Counter(10);
        return switch (name) {
            case "제한 없음" -> policy((a, f) -> true, (a, f) -> { }, null, null);
            case "계정마다 5번" -> new Policy() {
                public boolean open(String a, String f, boolean k, long t) { return byAccount.open(a, t); }
                public void failed(String a, String f, boolean k, long t) { byAccount.failed(a, t); } };
            case "접속 주소마다 20번" -> new Policy() {
                public boolean open(String a, String f, boolean k, long t) { return byFrom.open(f, t); }
                public void failed(String a, String f, boolean k, long t) { byFrom.failed(f, t); } };
            // #region mixed
            default -> new Policy() {           // 전에 로그인한 적 있는 기기는 따로 세요
                public boolean open(String who, String from, boolean known, long now) {
                    return byFrom.open(from, now)
                            && (known ? friend : stranger).open(who, now);
                }
                public void failed(String who, String from, boolean known, long now) {
                    byFrom.failed(from, now);
                    (known ? friend : stranger).failed(who, now);
                } };
            // #endregion
        };
    }
    static Policy policy(BiFunction<String, String, Boolean> open, java.util.function.BiConsumer<String, String> failed, Object a, Object b) {
        return new Policy() { public boolean open(String x, String f, boolean k, long t) { return open.apply(x, f); } public void failed(String x, String f, boolean k, long t) { failed.accept(x, f); } };
    }

    public static void main(String[] args) {
        int[] w = {25, 15, 16, 16};
        row(w, "규칙", "한 계정 집중", "계정마다 한 번", "주소 200개로 u1", "u1 본인");
        for (String name : new String[]{"제한 없음", "계정마다 5번", "접속 주소마다 20번", "주소 + 계정 + 아는 기기"}) {
            var one = of(name); int a = 0; for (long t = 0; t < 3600; t++) if (one.open("u1", "ip-1", false, t)) { a++; one.failed("u1", "ip-1", false, t); }
            var spray = of(name); int b = 0; for (long t = 0; t < 3600; t++) if (spray.open("m" + t, "ip-1", false, t)) { b++; spray.failed("m" + t, "ip-1", false, t); }
            var many = of(name); int c = 0; boolean mine = true; for (long t = 0; t < 3600; t++) { String from = "ip-" + t % 200; if (many.open("u1", from, false, t)) { c++; many.failed("u1", from, false, t); } if (t % 600 == 300) mine &= many.open("u1", "ip-home", true, t); }
            row(w, name, String.format("%,d번", a), String.format("%,d번", b), String.format("%,d번", c), mine ? "로그인됨" : "잠김");
        }
        say(""); say("한 시간(3,600번 시도) 동안 비밀번호를 실제로 확인해 준 횟수예요. 적을수록 좋아요.");
    }
}
