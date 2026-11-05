import java.util.*;

/** instanceof 패턴 매칭: 검사 + 캐스트 + 변수 선언을 한 번에 */
public class Patterns {

    // ① 옛날 방식 vs 패턴
    static int lengthOld(Object o) {
        if (o instanceof String) {
            String s = (String) o;          // 검사하고, 또 캐스트하고, 변수 만들고
            return s.length();
        }
        return -1;
    }
    static int lengthNew(Object o) {
        if (o instanceof String s) return s.length();   // 한 번에
        return -1;
    }

    // ② &&와 함께: 오른쪽에서 이미 s를 쓸 수 있어요
    static boolean isLongString(Object o) {
        return o instanceof String s && s.length() > 5;
    }

    // ③ 흐름 범위(flow scoping): 부정 + 조기 반환이면 if 뒤에서 s를 써요
    static String shout(Object o) {
        if (!(o instanceof String s)) {
            return "문자열 아님";
        }
        return s.toUpperCase() + "!";       // 여기서 s가 살아 있어요
    }

    // ④ equals를 한 줄로 (04-17)
    record Point(int x, int y) {
        @Override public boolean equals(Object o) {
            return o instanceof Point p && x == p.x && y == p.y;
        }
    }

    // ⑤ 함정: 필드와 같은 이름의 패턴 변수
    static String name = "필드";
    static String which(Object o) {
        if (o instanceof String name) {
            return "패턴 변수 → " + name;
        }
        return "필드 → " + name;            // 여기서 name은 다시 필드
    }

    // ⑥ 제네릭: 안전한 경우만 허용
    static int firstLen(Collection<String> c) {
        if (c instanceof List<String> list && !list.isEmpty()) return list.get(0).length();
        return -1;
    }

    public static void main(String[] args) {
        System.out.println("① " + lengthOld("hello") + " " + lengthNew("hello") + " " + lengthNew(42));
        System.out.println("② " + isLongString("hi") + " " + isLongString("hello world") + " " + isLongString(null));
        System.out.println("③ " + shout("hey") + " / " + shout(3.14));
        System.out.println("④ " + new Point(1, 2).equals(new Point(1, 2)) + " " + new Point(1, 2).equals("x"));
        System.out.println("⑤ " + which("인자") + " / " + which(7));
        System.out.println("⑥ " + firstLen(List.of("java", "c")) + " " + firstLen(Set.of("x")));
        Object nothing = null;
        System.out.println("null instanceof String s → " + (nothing instanceof String s));

        // ⑦ 패턴 변수는 final이 아니에요 (JDK 16부터)
        Object o = "abc";
        if (o instanceof String s) {
            s = s + "def";
            System.out.println("⑦ 재대입 가능: " + s);
        }
    }
}
