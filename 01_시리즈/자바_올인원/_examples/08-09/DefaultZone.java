import java.time.*;
import java.util.*;

/** JVM 기본 시간대는 어디서 오나 — 실행 환경을 바꿔 가며 돌려 보세요 */
public class DefaultZone {
    public static void main(String[] args) {
        Instant now = Instant.parse("2026-10-23T20:00:00Z");   // 고정 순간(서울 10/24 05:00)
        ZoneId def = ZoneId.systemDefault();
        System.out.printf("user.timezone=%-18s TZ=%-18s → 기본 시간대 %-16s | 같은 순간의 LocalDate %s, LocalDateTime %s%n",
                System.getProperty("user.timezone"), System.getenv("TZ"), def,
                LocalDate.ofInstant(now, def), LocalDateTime.ofInstant(now, def));
    }
}
