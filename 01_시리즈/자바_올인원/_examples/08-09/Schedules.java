import java.time.*;
import java.time.temporal.*;

/** "벽시계가 01:30/02:30이면 실행" 하는 단순 스케줄러를 서머타임 밤에 돌려 보면 */
public class Schedules {
    public static void main(String[] args) {
        ZoneId ny = ZoneId.of("America/New_York");
        for (LocalDate night : new LocalDate[]{LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 10, 25)}) {
            Instant start = night.atStartOfDay(ny).toInstant(), end = night.atTime(5, 0).atZone(ny).toInstant();
            int at0130 = 0, at0230 = 0;
            StringBuilder hits = new StringBuilder();
            for (Instant t = start; t.isBefore(end); t = t.plus(1, ChronoUnit.MINUTES)) {   // 1분마다 벽시계 확인
                LocalTime wall = t.atZone(ny).toLocalTime();
                if (wall.equals(LocalTime.of(1, 30))) { at0130++; hits.append(t).append(' '); }
                if (wall.equals(LocalTime.of(2, 30))) at0230++;
            }
            System.out.printf("%s 뉴욕: 벽시계 01:30 → %d번 실행, 02:30 → %d번 실행  %s%n", night, at0130, at0230, hits);
        }
        // UTC로 예약하면 매일 정확히 한 번
        System.out.println("UTC 06:30 예약 → 3/7 뉴욕 벽시계 " + LocalDate.of(2026, 3, 7).atTime(6, 30).atZone(ZoneOffset.UTC).withZoneSameInstant(ny).toLocalTime()
                + ", 3/9 " + LocalDate.of(2026, 3, 9).atTime(6, 30).atZone(ZoneOffset.UTC).withZoneSameInstant(ny).toLocalTime()
                + "  (매일 한 번이지만 현지 시각은 바뀜)");
    }
}
