import java.util.*;

/** Enum<E extends Enum<E>>: 같은 열거형끼리만 비교·모으기 */
public class EnumBound {
    enum Color { RED, GREEN, BLUE }
    enum Size { S, M, L }
    enum Op {
        PLUS  { int apply(int a, int b) { return a + b; } },     // 상수별 몸체 → 익명 하위 클래스
        TIMES { int apply(int a, int b) { return a * b; } };
        abstract int apply(int a, int b);
    }

    interface Labeled { String label(); }
    enum Grade implements Labeled {
        GOLD("골드"), SILVER("실버");
        private final String label;
        Grade(String label) { this.label = label; }
        public String label() { return label; }
    }
    // 교집합 + 재귀적 바운드: "열거형이면서 Labeled인 타입"만 받는다 (Effective Java 아이템 38)
    static <T extends Enum<T> & Labeled> String labels(Class<T> type) {
        StringBuilder sb = new StringBuilder();
        for (T t : type.getEnumConstants()) sb.append(t.name()).append('=').append(t.label()).append(' ');
        return sb.toString().trim();
    }

    // 직접 만든 "열거형 전용" 유틸: E가 자기 자신의 Enum이어야 ordinal·compareTo·getDeclaringClass를 쓸 수 있다
    static <E extends Enum<E>> E next(E e) {
        E[] all = e.getDeclaringClass().getEnumConstants();        // Class<E> → E[]
        return all[(e.ordinal() + 1) % all.length];
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void main(String[] args) {
        System.out.println("① RED.compareTo(BLUE) = " + Color.RED.compareTo(Color.BLUE) + ", next(BLUE) = " + next(Color.BLUE) + ", next(L) = " + next(Size.L));

        System.out.println("② PLUS.getClass() = " + Op.PLUS.getClass().getName() + ", getDeclaringClass() = " + Op.PLUS.getDeclaringClass().getName()
                + ", PLUS.compareTo(TIMES) = " + Op.PLUS.compareTo(Op.TIMES));

        Comparable raw = Color.RED;
        try { raw.compareTo(Size.S); }
        catch (ClassCastException e) { System.out.println("③ raw: RED.compareTo(Size.S) → ClassCastException, message=" + e.getMessage() + " @ " + e.getStackTrace()[0]); }
        try { raw.compareTo("RED"); }
        catch (ClassCastException e) { System.out.println("   raw: RED.compareTo(\"RED\") → " + e.getMessage().replaceAll(" \\(.*", "") + " @ " + e.getStackTrace()[0]); }

        EnumSet<Color> warm = EnumSet.of(Color.RED);
        EnumMap<Size, Integer> stock = new EnumMap<>(Size.class);
        stock.put(Size.M, 3);
        System.out.println("④ EnumSet.complementOf(warm) = " + EnumSet.complementOf(warm) + ", EnumMap = " + stock
                + ", Enum.valueOf(Size.class, \"L\") = " + Enum.valueOf(Size.class, "L"));
        System.out.println("⑤ labels(Grade.class) → " + labels(Grade.class));
    }
}
