import java.util.*;

/** 16-04 퀴즈 2 — 출력을 예측해 보세요. (세대별 GC를 아주 단순하게 흉내 낸 프로그램) */
public class Quiz {
    public static void main(String[] args) {
        int threshold = 2, capacity = 2;                       // 나이 2가 되면 승격 · Survivor에는 최대 2개
        Map<String, Integer> survivor = new LinkedHashMap<>(); // 이름 → 나이
        List<String> old = new ArrayList<>();
        String[][] born = { { "A", "B", "C" }, { "D" }, { "E", "F", "G" } };   // GC 1·2·3 직전에 Eden에서 태어남
        Map<String, Integer> death = Map.of("A", 1, "D", 3);                   // 이 번호의 GC 때는 이미 죽어 있음
        for (int gc = 1; gc <= 3; gc++) {
            Map<String, Integer> next = new LinkedHashMap<>();
            for (var e : survivor.entrySet()) {                 // 먼저 Survivor에 있던 것
                if (death.getOrDefault(e.getKey(), 99) <= gc) continue;
                int age = e.getValue() + 1;
                if (age >= threshold) old.add(e.getKey()); else next.put(e.getKey(), age);
            }
            for (String n : born[gc - 1]) {                     // 그다음 Eden에서 살아남은 것
                if (death.getOrDefault(n, 99) <= gc) continue;
                if (next.size() < capacity) next.put(n, 1); else old.add(n + "!");   // 자리가 없으면 바로 승격
            }
            survivor = next;
            System.out.println("GC" + gc + " S=" + survivor + " O=" + old);
        }
    }
}
