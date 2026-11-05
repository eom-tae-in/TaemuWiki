import java.util.Locale;

/** 형식 지정자 한 바퀴 — %[인자번호$][플래그][너비][.정밀도]변환 */
public class FormatTour {
    static void p(String fmt, Object... args) {
        System.out.printf("%-14s → [%s]%n", fmt, String.format(Locale.ROOT, fmt, args));
    }
    public static void main(String[] args) {
        p("%d", 42);            p("%5d", 42);         p("%-5d", 42);        p("%05d", 42);
        p("%,d", 1234567);      p("%+d", 42);         p("%(d", -42);        p("% d", 42);
        p("%x", 255);           p("%#x", 255);        p("%08X", 255);       p("%o", 8);
        p("%f", 3.14159);       p("%.2f", 3.14159);   p("%10.3f", 3.14159); p("%e", 12345.678);
        p("%g", 0.00012345);    p("%,.2f", 1234567.891);
        p("%s", "java");        p("%10s", "java");    p("%-10s|", "java");  p("%.2s", "java");
        p("%S", "java");        p("%c", 'A');         p("%c", 0x1F600);     p("%b", (Object) null);
        p("%b", "false");       p("%h", "hi");        p("%%");              p("%n");
        p("%2$s-%1$s", "a", "b");                     p("%s %<s %s", "x", "y");
    }
}
