import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 27-03 퀴즈 2: 출력 예측 — 제네릭 지우기, 오토박싱, 가변 인자, enum. */
public class Quiz {
    enum Size { S, M, L }

    static String f(Object o) { return "Object"; }
    static String f(int... xs) { return "varargs"; }
    static String f(long x) { return "long"; }

    public static void main(String[] args) {
        List<String> a = new ArrayList<>();
        List<Integer> b = new ArrayList<>();
        System.out.println((a.getClass() == b.getClass()) + " " + Arrays.asList(new int[] {1, 2, 3}).size() + " " + Arrays.asList(1, 2, 3).size());

        Integer x = 127, y = 127, p = 128, q = 128;
        System.out.println((x == y) + " " + (p == q) + " " + p.equals(q) + " " + f(1) + " " + f(Integer.valueOf(1)));

        Map<Size, Integer> m = new HashMap<>();
        String got;
        try {
            int v = m.get(Size.M);
            got = String.valueOf(v);
        } catch (NullPointerException e) {
            got = "NPE";
        }
        System.out.println(got + " " + Size.valueOf("L").ordinal() + " " + EnumSet.complementOf(EnumSet.of(Size.M)));
    }
}
