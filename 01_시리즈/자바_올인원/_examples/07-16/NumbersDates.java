import java.text.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

/** 로캘별 숫자·통화·날짜 */
public class NumbersDates {
    public static void main(String[] args) {
        long n = 1234567;
        double money = 12000;
        for (Locale l : new Locale[]{Locale.KOREA, Locale.US, Locale.GERMANY, Locale.of("ar", "EG")}) {
            System.out.printf("%-6s 숫자 %-16s 통화 %-14s 퍼센트 %s%n", l.toLanguageTag(),
                    NumberFormat.getNumberInstance(l).format(n),
                    NumberFormat.getCurrencyInstance(l).format(money),
                    NumberFormat.getPercentInstance(l).format(0.075));
        }

        // 날짜: java.time + 로캘 (SimpleDateFormat 아님!)
        LocalDate d = LocalDate.of(2026, 10, 23);
        for (Locale l : new Locale[]{Locale.KOREA, Locale.US, Locale.FRANCE}) {
            String formatted = d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(l));
            System.out.printf("날짜(%s): %s%n", l.toLanguageTag(), formatted);
        }

        // 파싱도 로캘을 따라야 해요
        try {
            Number parsed = NumberFormat.getInstance(Locale.GERMANY).parse("1.234.567,89");
            System.out.println("독일어 \"1.234.567,89\" 파싱 = " + parsed);
        } catch (ParseException e) { System.out.println(e.getMessage()); }
    }
}
