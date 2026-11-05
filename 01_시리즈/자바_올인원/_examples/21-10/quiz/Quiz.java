import java.math.BigDecimal;

public class Quiz {
    public static void main(String[] args) {
        String a = "주문", b = new String("주문"), c = "주" + "문", d = "주", e = d + "문";
        System.out.println((a == b) + " " + (a == c) + " " + (a == e) + " " + a.equals(e));

        BigDecimal x = new BigDecimal(0.1);
        System.out.println((x.compareTo(new BigDecimal("0.1")) == 0) + " " + BigDecimal.valueOf(0.1));

        String s = " kim ";
        s.trim();
        BigDecimal total = BigDecimal.ZERO;
        total.add(BigDecimal.TEN);
        System.out.println("[" + s + "] " + total);
    }
}
