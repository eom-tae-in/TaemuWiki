import java.time.*;
import java.util.*;

/** 시간을 주입받는 설계 vs now()를 직접 부르는 설계 */
public class Testable {
    // ❌ 숨은 의존성: 테스트에서 '오늘'을 바꿀 수 없다
    static class CouponHard {
        boolean isExpired(LocalDate expiry) { return LocalDate.now().isAfter(expiry); }
    }

    // ✅ 시계를 주입받는다 (운영: Clock.system(서울), 테스트: 고정·조작 가능한 시계)
    static class Coupon {
        private final Clock clock;
        Coupon(Clock clock) { this.clock = clock; }
        boolean isExpired(LocalDate expiry) { return LocalDate.now(clock).isAfter(expiry); }
    }

    // ✅ 순간만 필요하면 더 좁은 InstantSource(17+)
    static class TokenIssuer {
        private final InstantSource source;
        TokenIssuer(InstantSource source) { this.source = source; }
        Instant expiresAt() { return source.instant().plus(Duration.ofMinutes(30)); }
    }

    // 테스트용: 앞으로 감을 수 있는 시계
    static final class MutableClock extends Clock {
        private volatile Instant now; private final ZoneId zone;   // Clock은 스레드 안전해야 한다
        MutableClock(Instant start, ZoneId zone) { this.now = start; this.zone = zone; }
        void advance(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return zone; }
        @Override public Clock withZone(ZoneId z) { return new MutableClock(now, z); }
        @Override public Instant instant() { return now; }
    }

    public static void main(String[] args) {
        LocalDate expiry = LocalDate.of(2026, 12, 31);
        ZoneId seoul = ZoneId.of("Asia/Seoul");

        // ① 만료일 '경계' 테스트: 서울 12/31 23:59:59 → 아직 유효, 1초 뒤 → 만료
        MutableClock clock = new MutableClock(LocalDateTime.of(2026, 12, 31, 23, 59, 59).atZone(seoul).toInstant(), seoul);
        Coupon c = new Coupon(clock);
        System.out.print("① 12/31 23:59:59 만료? " + c.isExpired(expiry));
        clock.advance(Duration.ofSeconds(1));
        System.out.println(" → 1초 뒤(" + LocalDateTime.now(clock) + ") 만료? " + c.isExpired(expiry));

        // ② 같은 순간이라도 시계의 시간대가 '오늘'을 정한다
        Clock utcView = clock.withZone(ZoneOffset.UTC);
        System.out.println("② 같은 순간, UTC 시계의 오늘 = " + LocalDate.now(utcView) + " → 만료? " + new Coupon(utcView).isExpired(expiry)
                + "  (서버 시간대에 기대면 한국 사용자에게 9시간 늦게 만료)");

        // ③ InstantSource
        TokenIssuer t = new TokenIssuer(InstantSource.fixed(Instant.parse("2026-10-23T07:30:00Z")));
        System.out.println("③ 토큰 만료 = " + t.expiresAt() + ", Clock도 InstantSource? " + (Clock.systemUTC() instanceof InstantSource));

        // ④ LocalDate.now()는 '부를 때마다' 기본 시간대를 읽는다
        TimeZone saved = TimeZone.getDefault();
        Clock base = Clock.fixed(Instant.parse("2026-10-23T20:00:00Z"), ZoneOffset.UTC);
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
        String a = LocalDate.now(base.withZone(ZoneId.systemDefault())).toString();
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        String b = LocalDate.now(base.withZone(ZoneId.systemDefault())).toString();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
        Clock cached = Clock.systemDefaultZone();                 // 만드는 순간의 기본 시간대를 붙잡는다
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        String cachedZone = cached.getZone().toString(), freshZone = Clock.systemDefaultZone().getZone().toString();
        TimeZone.setDefault(saved);
        System.out.println("④ 같은 순간 2026-10-23T20:00Z, 기본 시간대 서울 → " + a + ", 뉴욕 → " + b);
        System.out.println("   기본 시간대를 바꾼 뒤: 미리 만든 시계 " + cachedZone + ", 새로 만든 시계 " + freshZone);
    }
}
