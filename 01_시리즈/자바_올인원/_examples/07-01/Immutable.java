import java.util.*;

/** String은 바뀌지 않는다: "바꾸는" 메서드는 모두 새 객체를 돌려줘요. */
public class Immutable {
    public static void main(String[] args) {
        // ① 메서드는 원본을 바꾸지 않아요
        String name = "java";
        String upper = name.toUpperCase();
        name.concat(" 25");                          // 결과를 버림 → 아무 일도 안 일어남
        System.out.println("① name=" + name + ", upper=" + upper);

        // ② 변수에 다시 대입하는 것 ≠ 객체를 바꾸는 것
        String s = "a";
        String alias = s;
        s = s + "b";                                  // s가 "새 객체"를 가리킬 뿐
        System.out.println("② s=" + s + ", alias=" + alias + ", 같은 객체? " + (s == alias));

        // ③ 바뀔 게 없으면 "자기 자신"을 그대로 돌려줘요 (불변이라 안전한 최적화)
        String w = "hello";
        System.out.println("③ toLowerCase:" + (w.toLowerCase() == w)
                + " replace:" + (w.replace('z', 'x') == w)
                + " substring(0):" + (w.substring(0) == w)
                + " strip:" + (w.strip() == w)
                + " concat(\"\"):" + (w.concat("") == w)
                + " | 바뀌면 → " + (w.toUpperCase() == w));

        // ④ 불변이라 HashMap의 키로 안전해요 — 가변 키와 비교
        Map<String, Integer> byName = new HashMap<>();
        String key = "taein";
        byName.put(key, 1);
        key = key.toUpperCase();                      // 원래 키 객체는 그대로
        System.out.println("④ String 키: " + byName.get("taein"));

        Map<List<String>, Integer> byList = new HashMap<>();
        List<String> listKey = new ArrayList<>(List.of("taein"));
        byList.put(listKey, 1);
        listKey.add("kim");                           // 키 객체의 내용이 바뀜 → hashCode가 바뀜
        System.out.println("   List 키: get(같은 객체)=" + byList.get(listKey)
                + ", containsKey=" + byList.containsKey(listKey) + ", size=" + byList.size());

        // ⑤ final 변수 ≠ 불변 객체
        final StringBuilder sb = new StringBuilder("a");
        sb.append("b");                               // final이어도 객체 내용은 바뀜
        System.out.println("⑤ final StringBuilder: " + sb);

        // ⑥ 반복 연결은 매번 새 객체
        String acc = "";
        Set<Integer> ids = new HashSet<>();
        for (int i = 0; i < 5; i++) { acc += i; ids.add(System.identityHashCode(acc)); }
        System.out.println("⑥ acc=" + acc + ", 서로 다른 객체 수=" + ids.size());
    }
}
