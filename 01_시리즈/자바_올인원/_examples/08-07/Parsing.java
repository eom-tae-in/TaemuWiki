import java.time.*;
import java.time.format.*;
import java.time.temporal.*;
import java.util.*;

/** 파싱: 해석 엄격도, 실패 메시지, 로캘, 공백 */
public class Parsing {
    public static void main(String[] args) {
        // ① ResolverStyle: 2월 30일을 어떻게 읽나
        for (ResolverStyle rs : ResolverStyle.values()) {
            for (String pat : new String[]{"yyyy-MM-dd", "uuuu-MM-dd"}) {
                DateTimeFormatter f = DateTimeFormatter.ofPattern(pat).withResolverStyle(rs);
                System.out.printf("① %-7s %-10s \"2026-02-30\" → %s%n", rs, pat, tryParse(() -> LocalDate.parse("2026-02-30", f)));
            }
        }
        System.out.println("   ISO_LOCAL_DATE(STRICT) \"2026-02-30\" → " + tryParse(() -> LocalDate.parse("2026-02-30")));

        // ② 실패 메시지는 위치를 알려 준다
        System.out.println("② " + tryParse(() -> LocalDate.parse("2026/10/23")));
        System.out.println("   " + tryParse(() -> LocalDateTime.parse("2026-10-23 16:30")));

        // ③ 로캘과 대소문자
        DateTimeFormatter mmm = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.US);
        System.out.println("③ \"23 Oct 2026\" → " + tryParse(() -> LocalDate.parse("23 Oct 2026", mmm))
                + ", \"23 OCT 2026\" → " + tryParse(() -> LocalDate.parse("23 OCT 2026", mmm)));
        DateTimeFormatter ci = new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM uuuu").toFormatter(Locale.US);
        System.out.println("   parseCaseInsensitive → " + tryParse(() -> LocalDate.parse("23 OCT 2026", ci))
                + ", 한국어 로캘로 \"23 Oct 2026\" → " + tryParse(() -> LocalDate.parse("23 Oct 2026", mmm.withLocale(Locale.KOREA))));

        // ④ 사람이 친 "4:30 PM"(보통 공백)을 로캘 포맷으로 읽으면
        DateTimeFormatter shortUs = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.US);
        System.out.println("④ \"4:30 PM\"(U+0020) → " + tryParse(() -> LocalTime.parse("4:30 PM", shortUs))
                + "\n   \"4:30\\u202FPM\" → " + tryParse(() -> LocalTime.parse("4:30 PM", shortUs)));
        DateTimeFormatter lenient = new DateTimeFormatterBuilder().parseLenient()
                .appendLocalized(null, FormatStyle.SHORT).toFormatter(Locale.US);
        System.out.println("   parseLenient() → " + tryParse(() -> LocalTime.parse("4:30 PM", lenient))
                + ", 패턴 \"h:mm a\" → " + tryParse(() -> LocalTime.parse("4:30 PM", DateTimeFormatter.ofPattern("h:mm a", Locale.US))));

        // ⑤ 선택 구간 [ ] 과 parseBest
        DateTimeFormatter opt = DateTimeFormatter.ofPattern("uuuu-MM-dd['T'HH:mm][XXX]");
        for (String s : new String[]{"2026-10-23", "2026-10-23T16:30", "2026-10-23T16:30+09:00"}) {
            TemporalAccessor ta = opt.parseBest(s, OffsetDateTime::from, LocalDateTime::from, LocalDate::from);
            System.out.println("⑤ " + s + " → " + ta.getClass().getSimpleName() + " " + ta);
        }
    }

    static String tryParse(java.util.function.Supplier<Object> s) {
        try { return String.valueOf(s.get()); } catch (DateTimeParseException e) { return "✗ " + e.getMessage(); }
        catch (DateTimeException e) { return "✗ " + e.getMessage(); }
    }
}
