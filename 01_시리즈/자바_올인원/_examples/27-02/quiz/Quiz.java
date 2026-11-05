import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.GregorianCalendar;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.TimeZone;
import java.util.Vector;

/** 27-02 퀴즈 2: 출력 예측 — 1.0·1.1 시절 API가 지금도 하는 일. */
public class Quiz {
    @SuppressWarnings("deprecation")
    public static void main(String[] args) {
        Hashtable<String, Integer> table = new Hashtable<>();
        Vector<String> v = new Vector<>(List.of("x", "y", "z"));
        Enumeration<String> e = v.elements();
        String first = e.nextElement();
        v.add(0, "w");
        System.out.println(first + " " + e.nextElement() + " " + Collections.list(e) + " " + (table instanceof Map));

        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        Calendar c = new GregorianCalendar(2026, 12, 1);
        System.out.println(new Date(0).getYear() + " " + Calendar.JANUARY + " " + c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1));

        System.out.println("a,,b,".split(",").length + " " + new StringTokenizer("a,,b,", ",").countTokens() + " " + "a,,b,".split(",", -1).length);
    }
}
