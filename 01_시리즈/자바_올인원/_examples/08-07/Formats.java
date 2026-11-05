import java.time.*;
import java.time.format.*;
import java.util.*;

/** 미리 정의된 포맷, 패턴, 로캘별 포맷 */
public class Formats {
    public static void main(String[] args) {
        ZonedDateTime z = ZonedDateTime.of(2026, 10, 23, 16, 30, 5, 123_000_000, ZoneId.of("Asia/Seoul"));

        // ① ISO 상수: 기계끼리 주고받는 표준 형식
        System.out.println("① ISO_LOCAL_DATE      " + z.format(DateTimeFormatter.ISO_LOCAL_DATE));
        System.out.println("   ISO_OFFSET_DATE_TIME " + z.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        System.out.println("   ISO_ZONED_DATE_TIME  " + z.format(DateTimeFormatter.ISO_ZONED_DATE_TIME));
        System.out.println("   ISO_INSTANT          " + z.format(DateTimeFormatter.ISO_INSTANT));
        System.out.println("   BASIC_ISO_DATE       " + z.format(DateTimeFormatter.BASIC_ISO_DATE) + "   RFC_1123 " + z.format(DateTimeFormatter.RFC_1123_DATE_TIME));

        // ② 패턴: 사람이 정한 모양
        DateTimeFormatter p = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss.SSS");
        System.out.println("② " + z.format(p) + " | " + z.format(DateTimeFormatter.ofPattern("uuuu년 M월 d일 (E) a h시 m분", Locale.KOREAN))
                + " | " + z.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, uuuu h:mm a", Locale.US)));

        // ③ 로캘에 맡기는 포맷 (CLDR 데이터)
        for (Locale l : new Locale[]{Locale.KOREA, Locale.US, Locale.GERMANY, Locale.JAPAN}) {
            System.out.printf("③ %-6s FULL=%s | MEDIUM=%s | SHORT=%s%n", l,
                    z.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(l)),
                    z.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(l)),
                    z.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(l)));
        }

        // ④ 영어 시각의 'PM' 앞 공백은 보통 공백이 아니다
        String us = z.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.US));
        System.out.printf("④ \"%s\" 의 PM 앞 문자 = U+%04X (%s)%n", us, (int) us.charAt(us.indexOf('P') - 1),
                Character.getName(us.charAt(us.indexOf('P') - 1)));

        // ⑤ Instant는 시간대를 줘야 포맷할 수 있다
        Instant i = z.toInstant();
        try { DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").format(i); }
        catch (DateTimeException e) { System.out.println("⑤ 패턴으로 Instant 포맷 → " + e.getMessage()); }
        System.out.println("   withZone(Asia/Seoul) → " + DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withZone(ZoneId.of("Asia/Seoul")).format(i)
                + ", withZone(UTC) → " + DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withZone(ZoneOffset.UTC).format(i));
    }
}
