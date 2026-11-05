import java.time.*;
import java.util.*;

/** LocalDateTime.now()는 기본 시간대에 따라 달라진다 — 그리고 그 정보는 사라진다 */
public class NoZone {
    public static void main(String[] args) {
        Clock fixed = Clock.fixed(Instant.parse("2026-10-23T07:30:00Z"), ZoneOffset.UTC);
        for (String z : new String[]{"Asia/Seoul", "UTC", "America/New_York"}) {
            LocalDateTime ldt = LocalDateTime.now(fixed.withZone(ZoneId.of(z)));
            System.out.printf("① %-16s 서버에서 LocalDateTime.now() = %s%n", z, ldt);
        }
        System.out.println("   ↑ 같은 순간인데 값이 다르고, 어느 시간대였는지는 값에 남지 않아요");
        LocalDateTime saved = LocalDateTime.of(2026, 10, 23, 16, 30);
        System.out.println("② 저장된 " + saved + " 을 서울로 해석 → " + saved.atZone(ZoneId.of("Asia/Seoul")).toInstant()
                + ", UTC로 해석 → " + saved.atZone(ZoneOffset.UTC).toInstant() + "  (9시간 차이)");
    }
}
