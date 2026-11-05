import java.time.*;
import java.util.*;

/** 시계의 종류와 now(clock) */
public class Clocks {
    public static void main(String[] args) {
        // ① 시스템 시계: 순간은 같고 시간대만 다르다
        Clock utc = Clock.systemUTC(), seoul = Clock.system(ZoneId.of("Asia/Seoul"));
        System.out.println("① systemUTC zone = " + utc.getZone() + ", system(Asia/Seoul) zone = " + seoul.getZone()
                + ", systemDefaultZone zone = " + Clock.systemDefaultZone().getZone());

        // ② 고정 시계: 언제 실행해도 같은 '지금'
        Clock fixed = Clock.fixed(Instant.parse("2026-12-31T14:59:59Z"), ZoneId.of("Asia/Seoul"));
        System.out.println("② fixed: Instant.now = " + Instant.now(fixed) + ", LocalDate.now = " + LocalDate.now(fixed)
                + ", LocalDateTime.now = " + LocalDateTime.now(fixed) + ", ZonedDateTime.now = " + ZonedDateTime.now(fixed));
        System.out.println("   같은 순간, UTC 시계로: LocalDateTime.now = " + LocalDateTime.now(fixed.withZone(ZoneOffset.UTC)) + "  ← 벽시계가 9시간 다름");

        // ③ offset: 기준 시계를 일정량 앞당기거나 늦춘 시계
        Clock tomorrow = Clock.offset(fixed, Duration.ofDays(1)), oneSecLater = Clock.offset(fixed, Duration.ofSeconds(1));
        System.out.println("③ offset +1일 → " + LocalDateTime.now(tomorrow) + ", +1초 → " + LocalDateTime.now(oneSecLater) + " (해가 바뀜)");

        // ④ tick: 정해진 단위로 잘린 시계
        Clock odd = Clock.fixed(Instant.parse("2026-10-23T07:31:42.987654321Z"), ZoneOffset.UTC);
        System.out.println("④ tickSeconds → " + Clock.tick(odd, Duration.ofSeconds(1)).instant() + ", tickMinutes → "
                + Clock.tick(odd, Duration.ofMinutes(1)).instant() + ", 마이크로초 → " + Clock.tick(odd, Duration.ofNanos(1000)).instant());

        // ⑤ 시스템 시계의 정밀도 (환경마다 다름)
        int micro = 0, nano = 0, milli = 0;
        for (int k = 0; k < 2000; k++) {
            int n = Instant.now().getNano();
            if (n % 1_000_000 == 0) milli++; else if (n % 1000 == 0) micro++; else nano++;
        }
        System.out.println("⑤ Instant.now() 2000번: 밀리초 단위 " + milli + ", 마이크로초 단위 " + micro + ", 나노초 단위 " + nano
                + " | currentTimeMillis와 같은 시계? " + (Math.abs(Clock.systemUTC().millis() - System.currentTimeMillis()) < 5));
    }
}
