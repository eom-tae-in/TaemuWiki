import java.util.*;
import java.util.stream.*;

/** 10-17 불변 컬렉션 — ①~⑦, ⑨ (⑧은 Sizes17) */
public class ImmutableDemo {
    public static void main(String[] args) {
        // ① 뷰 vs 복사: 원본을 바꾸면?
        List<String> src = new ArrayList<>(List.of("a", "b"));
        List<String> view = Collections.unmodifiableList(src);
        List<String> copy = List.copyOf(src);
        src.add("c");
        System.out.println("① 원본에 c 추가 후: 뷰 " + view + " · 복사 " + copy + " / view.add → " + attempt(() -> view.add("x")));

        // ② 바꾸는 메서드는 모두 UnsupportedOperationException — 아무것도 안 바뀌는 호출도
        List<Integer> im = List.of(3, 1, 2);
        System.out.println("② add → " + attempt(() -> im.add(4)) + " / set → " + attempt(() -> im.set(0, 9))
                + " / sort → " + attempt(() -> { im.sort(null); return "ok"; })
                + " / 빈 addAll → " + attempt(() -> List.of().addAll(List.of())));

        // ③ null 규칙
        List<String> withNull = Arrays.asList("x", null);
        System.out.println("③ List.of(null) → " + attempt(() -> List.of((Object) null)) + " / List.of(1).contains(null) → " + attempt(() -> List.of(1).contains(null))
                + " / List.copyOf(null 포함) → " + attempt(() -> List.copyOf(withNull))
                + " / Stream.toList(null 포함) → " + Stream.of("x", null).toList()
                + " / unmodifiableList(null 포함) → " + Collections.unmodifiableList(withNull));

        // ④ 중복 규칙: of는 거부, copyOf는 걸러 냄
        System.out.println("④ Set.of(1, 1) → " + attempt(() -> Set.of(1, 1)) + " / Map.of(\"a\",1,\"a\",2) → " + attempt(() -> Map.of("a", 1, "a", 2))
                + " / Set.copyOf(List.of(1, 1, 2)).size() → " + Set.copyOf(List.of(1, 1, 2)).size());

        // ⑤ 얕은 불변: 안의 원소는 바뀔 수 있어요
        StringBuilder sb = new StringBuilder("가");
        List<StringBuilder> shallow = List.of(sb);
        sb.append("나");
        System.out.println("⑤ List.of(sb) 후 sb.append → " + shallow);

        // ⑥ copyOf는 이미 불변이면 복사하지 않아요
        List<Integer> of = List.of(1, 2, 3), tl = Stream.of(1, 2, 3).toList();
        System.out.println("⑥ copyOf(List.of) 같은 객체? " + (List.copyOf(of) == of)
                + " / copyOf(unmodifiableList 뷰) 같은 객체? " + (List.copyOf(Collections.unmodifiableList(of)) == of)
                + " / copyOf(stream.toList()) 같은 객체? " + (List.copyOf(tl) == tl));

        // ⑦ 실제 클래스
        System.out.println("⑦ " + name(List.of()) + " · " + name(List.of(1)) + " · " + name(List.of(1, 2)) + " · " + name(List.of(1, 2, 3))
                + " · " + name(Set.of(1)) + " · " + name(Set.of(1, 2, 3)) + " · " + name(Map.of(1, 1)) + " · " + name(Map.of(1, 1, 2, 2)));
        System.out.println("  toList() → " + name(Stream.of(1).toList()) + " · Collectors.toList() → " + name(Stream.of(1).collect(Collectors.toList()))
                + " · toUnmodifiableList() → " + name(Stream.of(1).collect(Collectors.toUnmodifiableList()))
                + " · unmodifiableList → " + name(Collections.unmodifiableList(new ArrayList<>())));

        // ⑨ Set.of·Map.of의 반복 순서 — 프로그램을 여러 번 실행해 비교해 보세요
        System.out.println("⑨ " + Set.of("apple", "banana", "cherry", "date", "fig") + " " + Map.of(1, "a", 2, "b", 3, "c") + " " + Set.of(1, 2));
    }

    static String name(Object o) { return o.getClass().getName().replace("java.util.", ""); }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName() + (e.getMessage() != null && e.getMessage().length() < 40 ? ": " + e.getMessage() : ""); }
    }
}
