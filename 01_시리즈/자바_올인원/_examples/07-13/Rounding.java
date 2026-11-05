import java.math.*;

/** RoundingMode 8가지를 한 표로 */
public class Rounding {
    public static void main(String[] args) {
        String[] values = {"5.5", "2.5", "1.6", "1.1", "1.0", "-1.0", "-1.1", "-1.6", "-2.5", "-5.5"};
        System.out.printf("%-12s", "값");
        for (String v : values) System.out.printf("%6s", v);
        System.out.println();
        for (RoundingMode m : RoundingMode.values()) {
            System.out.printf("%-12s", m);
            for (String v : values) {
                try { System.out.printf("%6s", new BigDecimal(v).setScale(0, m)); }
                catch (ArithmeticException e) { System.out.printf("%6s", "예외"); }
            }
            System.out.println();
        }
    }
}
