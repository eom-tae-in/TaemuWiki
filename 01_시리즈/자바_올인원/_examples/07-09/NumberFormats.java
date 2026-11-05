import java.text.*;
import java.util.Locale;

/** Formatter 말고 다른 도구들: DecimalFormat, 축약 숫자, MessageFormat */
public class NumberFormats {
    public static void main(String[] args) {
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ROOT));
        System.out.println("① DecimalFormat \"#,##0.00\": " + df.format(1234.5) + " / " + df.format(0.5));
        DecimalFormat pct = new DecimalFormat("0.0%", DecimalFormatSymbols.getInstance(Locale.ROOT));
        System.out.println("② 퍼센트 \"0.0%\": " + pct.format(0.1234));

        NumberFormat compactKo = NumberFormat.getCompactNumberInstance(Locale.KOREA, NumberFormat.Style.SHORT);
        NumberFormat compactUs = NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT);
        for (long n : new long[]{1_234, 12_345, 1_234_567, 123_456_789}) {
            System.out.printf("③ %,12d  →  한국어 %-6s  영어 %s%n", n, compactKo.format(n), compactUs.format(n));
        }

        System.out.println("④ 통화: " + NumberFormat.getCurrencyInstance(Locale.KOREA).format(12000)
                + " / " + NumberFormat.getCurrencyInstance(Locale.US).format(12000));

        System.out.println("⑤ MessageFormat: " + MessageFormat.format("{0}님, 주문 {1}건이 있어요", "태인", 3));
        System.out.println("   작은따옴표 함정: " + MessageFormat.format("It's {0}", "ok")
                + "  vs  " + MessageFormat.format("It''s {0}", "ok"));
        System.out.println("   숫자 인자: " + MessageFormat.format("{0}", 1234567) + "  vs  {0,number,#}: "
                + MessageFormat.format("{0,number,#}", 1234567));
    }
}
