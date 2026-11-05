import java.util.ArrayList;
import java.util.List;

public class Quiz {
    static String probe(Runnable r) {
        try { r.run(); return "ok"; }
        catch (RuntimeException e) { return e.getClass().getSimpleName().replace("IndexOutOfBoundsException", "IOOBE"); }
    }

    public static void main(String[] args) {
        int i = 5;
        System.out.println(probe(() -> List.of(1, 2, 3).get(i)) + " " + probe(() -> List.of(1, 2).get(i))
                + " " + probe(() -> new ArrayList<>(List.of(1, 2, 3)).get(i)));
        System.out.println("Aa".hashCode() + " " + "BB".hashCode() + " " + Long.hashCode(1L << 32) + " " + Boolean.hashCode(true));
        System.out.println(Math.abs(Integer.MIN_VALUE) + " " + Math.floorMod(-7, 3) + " " + (-7 % 3));
    }
}
