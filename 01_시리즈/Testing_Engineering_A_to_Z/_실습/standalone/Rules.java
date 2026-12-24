import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** 조건 여섯 개, 조합 64개를 결정표와 두 조건씩 묶기로 줄여 봐요. java Rules.java */
public class Rules {
    // #region decide
    record Ask(boolean login, boolean allowed, boolean complete,
               boolean usedKey, boolean sameBike, boolean free) {}

    static String decide(Ask a) {
        if (!a.login)    return "401";
        if (!a.allowed)  return "403";
        if (!a.complete) return "400";
        if (a.usedKey)   return a.sameBike ? "201 처음 결과" : "409 KEY_REUSED";
        return a.free ? "201 새 승인" : "409 BIKE_UNAVAILABLE";
    }
    // #endregion

    // #region bugs
    /** 결함: 이미 쓴 키라도 새 자전거가 비어 있으면 승인해 버려요. */
    static String wrong(Ask a) {
        if (a.login && a.allowed && a.complete && a.usedKey && !a.sameBike && a.free) return "201 새 승인";
        return decide(a);
    }

    /** 결함: 권한보다 입력을 먼저 봐요. */
    static String wrongOrder(Ask a) {
        if (a.login && !a.complete) return "400";
        return decide(a);
    }
    // #endregion

    static Ask of(int bits) {
        return new Ask((bits & 32) != 0, (bits & 16) != 0, (bits & 8) != 0,
                (bits & 4) != 0, (bits & 2) != 0, (bits & 1) != 0);
    }

    public static void main(String[] args) {
        Map<String, Integer> count = new LinkedHashMap<>();
        for (int i = 63; i >= 0; i--) count.merge(decide(of(i)), 1, Integer::sum);
        System.out.println("64개 조합을 결과로 묶으면 " + count);

        // 앞의 세 조건은 참으로 두고, 뒤의 세 조건만 두 개씩 짝지어 봐요
        // #region pairs
        List<Ask> four = List.of(
                new Ask(true, true, true, true, true, true),      // 쓴 키, 같은 자전거, 비어 있음
                new Ask(true, true, true, true, false, false),    // 쓴 키, 다른 자전거, 사용 중
                new Ask(true, true, true, false, true, false),    // 새 키, 같은 자전거, 사용 중
                new Ask(true, true, true, false, false, true));   // 새 키, 다른 자전거, 비어 있음
        // #endregion
        System.out.println("네 줄이 덮은 두 조건 조합: " + pairs(four) + " / 12");
        report("두 조건씩 네 줄", four);

        List<Ask> table = new ArrayList<>(List.of(of(0b011111), of(0b101111), of(0b110111),
                of(0b111111), of(0b111110), of(0b111101), of(0b111100), of(0b111011), of(0b111010)));
        table.add(of(0b100111));                                  // 권한도 없고 입력도 빠짐: 우선순위
        report("결정표 " + table.size() + "줄", table);

        List<Ask> six = allPairs();
        System.out.println("여섯 조건을 두 개씩 모두 덮는 데 " + six.size() + "줄");
        TreeSet<String> seen = new TreeSet<>();
        six.forEach(a -> seen.add(decide(a)));
        System.out.println("그 줄들이 실제로 만난 결과 " + seen.size() + " / " + count.size() + ": " + seen);
        report("여섯 조건 두 개씩", six);
    }

    static void report(String name, List<Ask> asks) {
        System.out.printf("%s | 쓴 키에 새 승인: %s | 확인 순서 바뀜: %s%n", name, find(asks, true), find(asks, false));
    }

    static String find(List<Ask> asks, boolean keyBug) {
        for (Ask a : asks) {
            String got = keyBug ? wrong(a) : wrongOrder(a);
            if (!got.equals(decide(a))) return "잡음(기대 " + decide(a) + ", 실제 " + got + ")";
        }
        return "놓침";
    }

    static int pairs(List<Ask> asks) {
        TreeSet<String> seen = new TreeSet<>();
        for (Ask a : asks) {
            boolean[] v = {a.usedKey, a.sameBike, a.free};
            for (int i = 0; i < 3; i++) for (int j = i + 1; j < 3; j++) seen.add(i + "" + v[i] + j + v[j]);
        }
        return seen.size();
    }

    /** 아직 못 본 짝을 가장 많이 덮는 조합을 하나씩 골라요. */
    static List<Ask> allPairs() {
        TreeSet<String> left = new TreeSet<>();
        for (int c = 0; c < 64; c++) left.addAll(pairsOf(c));
        List<Ask> out = new ArrayList<>();
        while (!left.isEmpty()) {
            int best = -1, most = -1;
            for (int c = 0; c < 64; c++) {
                int n = 0;
                for (String p : pairsOf(c)) if (left.contains(p)) n++;
                if (n > most) { most = n; best = c; }
            }
            left.removeAll(pairsOf(best));
            out.add(of(best));
        }
        return out;
    }

    static List<String> pairsOf(int c) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < 6; i++) for (int j = i + 1; j < 6; j++)
            out.add(i + ":" + ((c >> i) & 1) + "," + j + ":" + ((c >> j) & 1));
        return out;
    }
}
