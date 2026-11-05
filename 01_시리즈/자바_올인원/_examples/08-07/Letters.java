import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;

/** 패턴 글자의 함정: YYYY, mm, hh, DD, 그리고 시간대·오프셋 글자 */
public class Letters {
    public static void main(String[] args) {
        // ① yyyy(연도) vs YYYY(주 기반 연도) — 연말에 갈린다
        DateTimeFormatter y = DateTimeFormatter.ofPattern("yyyy-MM-dd"), Y = DateTimeFormatter.ofPattern("YYYY-MM-dd");
        for (Locale l : new Locale[]{Locale.KOREA, Locale.US, Locale.UK}) {
            StringBuilder sb = new StringBuilder();
            for (LocalDate d = LocalDate.of(2025, 12, 27); d.isBefore(LocalDate.of(2026, 1, 2)); d = d.plusDays(1)) {
                String out = d.format(Y.withLocale(l));
                sb.append(d.getDayOfMonth()).append('→').append(out.substring(0, 4)).append(out.startsWith("2026") && d.getYear() == 2025 ? "✗ " : "  ");
            }
            WeekFields wf = WeekFields.of(l);
            System.out.printf("① YYYY %-5s (주 시작 %s, 첫 주 최소 %d일) 12월 %s%n", l, wf.getFirstDayOfWeek(), wf.getMinimalDaysInFirstWeek(), sb);
        }
        System.out.println("   yyyy는 언제나: " + LocalDate.of(2025, 12, 29).format(y));

        // ② 대소문자 하나 차이
        LocalDateTime t = LocalDateTime.of(2026, 2, 5, 15, 7, 9);
        String[][] pairs = {{"MM", "mm"}, {"HH", "hh"}, {"dd", "DD"}, {"ss", "SS"}};
        StringBuilder sb = new StringBuilder("② 2026-02-05 15:07:09 → ");
        for (String[] pr : pairs) sb.append(pr[0]).append('=').append(t.format(DateTimeFormatter.ofPattern(pr[0])))
                .append(" vs ").append(pr[1]).append('=').append(t.format(DateTimeFormatter.ofPattern(pr[1]))).append(" | ");
        System.out.println(sb);
        System.out.println("   DD(올해 며칠째) 2026-12-31 → " + LocalDate.of(2026, 12, 31).format(DateTimeFormatter.ofPattern("DD"))
                + ", hh 오전·오후 없이 15시 → " + t.format(DateTimeFormatter.ofPattern("hh:mm")) + " (03시인지 15시인지 모름)");

        // ③ 시간대·오프셋 글자
        ZonedDateTime z = ZonedDateTime.of(2026, 10, 23, 16, 30, 0, 0, ZoneId.of("Asia/Seoul"));
        for (String pat : new String[]{"VV", "z", "zzzz", "O", "XXX", "xx", "Z"}) {
            System.out.printf("③ %-5s → %s%n", pat, z.format(DateTimeFormatter.ofPattern(pat, Locale.US)));
        }
        System.out.println("   'X' 와 'x' 의 차이(UTC일 때): XXX → " + z.withZoneSameInstant(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("XXX"))
                + ", xxx → " + z.withZoneSameInstant(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("xxx")));
    }
}
