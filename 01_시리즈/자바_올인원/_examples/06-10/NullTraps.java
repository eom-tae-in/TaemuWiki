import java.util.*;

/** NPE가 숨어 있는 곳들 — 코드만 보면 null이 안 보이는 경우 */
public class NullTraps {
    static void tryIt(String label, Runnable r) {
        try { r.run(); System.out.println(label + " → 정상"); }
        catch (NullPointerException e) { System.out.println(label + " → NPE: " + e.getMessage()); }
    }
    public static void main(String[] args) {
        Map<String, Integer> stock = new HashMap<>(Map.of("사과", 3));

        tryIt("① 언박싱: int n = map.get(\"배\")", () -> { int n = stock.get("배"); });
        tryIt("② 삼항 연산자: Integer x = true ? map.get(\"배\") : 0", () -> {
            Integer x = true ? stock.get("배") : 0;          // 결과 타입이 int로 정해져 언박싱!
        });
        tryIt("③ String.valueOf(null)", () -> System.out.println(String.valueOf(null)));   // char[] 오버로드 선택
        tryIt("④ String.valueOf((Object) null)", () -> System.out.println("   값: " + String.valueOf((Object) null)));
        tryIt("⑤ List.of(\"a\").contains(null)", () -> List.of("a").contains(null));        // 불변 컬렉션은 null 질문도 거부
        tryIt("⑥ new ArrayList<>(List.of(\"a\")).contains(null)", () -> new ArrayList<>(List.of("a")).contains(null));
        tryIt("⑦ List.of(\"a\", null)", () -> List.of("a", null));
        tryIt("⑧ for (String s : (List<String>) null)", () -> { List<String> list = null; for (String s : list) {} });
        tryIt("⑨ switch (status) — status가 null", () -> { String status = null; switch (status) { case "OK" -> {} default -> {} } });
        tryIt("⑩ synchronized (lock) — lock이 null", () -> { Object lock = null; synchronized (lock) {} });

        Map<String, String> m = new HashMap<>();
        m.put("별명", null);
        System.out.println("⑪ getOrDefault(\"별명\", \"없음\") → " + m.getOrDefault("별명", "없음") + "   ← 키가 있으면 null도 그대로!");
        System.out.println("⑫ \"OK\".equals(null) → " + "OK".equals(null) + ", Objects.equals(null, null) → " + Objects.equals(null, null));
    }
}
