import java.util.List;

public class Quiz {
    record P(int x, int y) { }

    public static void main(String[] args) {
        Integer a = 127, b = 127, c = 128, d = 128;
        System.out.println((a == b) + " " + (c == d) + " " + c.equals(d));

        P p = new P(1, 2), q = new P(1, 2);
        System.out.println((p == q) + " " + p.equals(q) + " " + (p.hashCode() == q.hashCode()));

        List<Integer> boxed = List.of(1000, 1000);
        System.out.println((boxed.get(0) == boxed.get(1)) + " " + (Short.valueOf((short) 50) == Short.valueOf((short) 50)) + " "
                + (Character.valueOf('가') == Character.valueOf('가')));
    }
}
