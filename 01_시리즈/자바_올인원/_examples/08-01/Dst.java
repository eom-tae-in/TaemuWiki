import java.time.*;

/** 서머타임: 없는 시각, 두 번 오는 시각, 23시간짜리 하루 */
public class Dst {
    public static void main(String[] args) {
        ZoneId ny = ZoneId.of("America/New_York");

        // ① 봄: 02:00 → 03:00 으로 건너뜀(gap). 02:30은 존재하지 않는다
        ZonedDateTime gap = ZonedDateTime.of(LocalDateTime.of(2026, 3, 8, 2, 30), ny);
        System.out.println("① 2026-03-08 02:30 뉴욕 → " + gap + "  (없는 시각이라 한 시간 뒤로 밀림)");
        System.out.println("   그 시각에 유효한 오프셋들: " + ny.getRules().getValidOffsets(LocalDateTime.of(2026, 3, 8, 2, 30)));

        // ② 가을: 02:00 → 01:00 으로 되돌아감(overlap). 01:30이 두 번 온다
        LocalDateTime twice = LocalDateTime.of(2026, 11, 1, 1, 30);
        ZonedDateTime first = ZonedDateTime.of(twice, ny);
        System.out.println("② 2026-11-01 01:30 뉴욕 → " + first + " (기본: 앞의 것)");
        System.out.println("   나중 것 → " + first.withLaterOffsetAtOverlap()
                + ", 두 순간의 차이 = " + Duration.between(first.toInstant(), first.withLaterOffsetAtOverlap().toInstant()));
        System.out.println("   유효한 오프셋들: " + ny.getRules().getValidOffsets(twice));

        // ③ 하루의 길이는 24시간이 아닐 수 있다
        for (LocalDate d : new LocalDate[]{LocalDate.of(2026, 3, 8), LocalDate.of(2026, 3, 9), LocalDate.of(2026, 11, 1)}) {
            Duration len = Duration.between(d.atStartOfDay(ny), d.plusDays(1).atStartOfDay(ny));
            System.out.println("③ 뉴욕 " + d + " 하루 길이 = " + len.toHours() + "시간");
        }

        // ④ 서울은 1988년 이후 서머타임 없음
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        System.out.println("④ 서울 1988-05-08 하루 길이 = "
                + Duration.between(LocalDate.of(1988, 5, 8).atStartOfDay(seoul), LocalDate.of(1988, 5, 9).atStartOfDay(seoul)).toHours()
                + "시간, 2026-03-08 = "
                + Duration.between(LocalDate.of(2026, 3, 8).atStartOfDay(seoul), LocalDate.of(2026, 3, 9).atStartOfDay(seoul)).toHours() + "시간");
    }
}
