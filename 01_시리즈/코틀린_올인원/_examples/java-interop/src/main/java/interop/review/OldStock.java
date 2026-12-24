// 노트: 40-99_Kotlin_JVM과_자바_상호운용_복습
package interop.review;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// region old
public class OldStock {
    private final Map<String, Integer> counts = new HashMap<>();

    public void put(String menu, int count) { counts.put(menu, count); }

    public Integer find(String menu) { return counts.get(menu); }

    public List<String> menus() { return List.copyOf(counts.keySet()); }
}
// endregion
