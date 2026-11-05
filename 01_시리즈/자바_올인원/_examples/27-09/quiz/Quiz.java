import java.util.Arrays;
import java.util.HexFormat;
import java.util.stream.Stream;

public class Quiz {
    sealed interface Shape permits Circle, Square, Poly { }
    record Circle(double r) implements Shape { }
    record Square(double side) implements Shape { }
    static non-sealed class Poly implements Shape { }
    static class Tri extends Poly { }

    static String kind(Shape s) {
        if (s instanceof Circle c) return "C" + (int) c.r();
        if (s instanceof Square q) return "S" + (int) q.side();
        return s.getClass().getSimpleName();
    }

    public static void main(String[] args) {
        System.out.println(Shape.class.isSealed() + " " + Shape.class.getPermittedSubclasses().length + " "
                + Poly.class.isSealed() + " " + Circle.class.isSealed());

        byte[] b = {10, -1, 0, 127};
        HexFormat hf = HexFormat.ofDelimiter(":").withUpperCase();
        System.out.println(hf.formatHex(b) + " " + HexFormat.of().toHexDigits((byte) 200) + " "
                + Arrays.toString(HexFormat.of().parseHex("0aff")));

        System.out.println(Stream.of(new Circle(1), new Square(2), new Tri()).map(Quiz::kind).toList() + " "
                + Tri.class.getSuperclass().getSimpleName() + " " + (Tri.class.getPermittedSubclasses() == null));
    }
}
