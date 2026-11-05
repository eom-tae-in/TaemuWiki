import java.time.*;
import java.time.format.*;
import java.time.temporal.*;

/** 윤초: 자바의 시간 척도는 하루를 항상 86,400초로 센다 */
public class LeapSecond {
    public static void main(String[] args) {
        // ① 2016-12-31 23:59:60 은 실제로 있었던 1초(마지막 윤초)
        TemporalAccessor ta = DateTimeFormatter.ISO_INSTANT.parse("2016-12-31T23:59:60Z");
        System.out.println("① 파싱 결과 Instant = " + Instant.from(ta)
                + ", 윤초였나? " + ta.query(DateTimeFormatter.parsedLeapSecond()));

        // ② 윤초를 끼고 있어도 자바는 60초로 센다(실제 SI 초로는 61초)
        Duration d = Duration.between(Instant.parse("2016-12-31T23:59:00Z"), Instant.parse("2017-01-01T00:00:00Z"));
        System.out.println("② 23:59:00 → 다음 날 00:00:00 = " + d.getSeconds() + "초 (실제로는 61초가 흘렀음)");

        // ③ LocalTime은 60초를 모른다
        try { LocalTime.of(23, 59, 60); } catch (DateTimeException e) { System.out.println("③ LocalTime.of(23,59,60) → " + e.getMessage()); }

        // ④ 하루 = 86,400초는 Java 시간 척도의 약속
        System.out.println("④ ChronoUnit.DAYS.getDuration() = " + ChronoUnit.DAYS.getDuration()
                + ", isDurationEstimated = " + ChronoUnit.DAYS.isDurationEstimated());
    }
}
