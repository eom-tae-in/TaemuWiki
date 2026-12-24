package study;

import study.charge.Rental;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/** 테스트에 중요한 값만 적게 해 주는 데이터 빌더. 부를 때마다 새 번호와 새 객체를 만들어요. */
// #region builder
public class RentalBuilder {
    private static final AtomicLong NEXT = new AtomicLong();
    private final String id = "R" + NEXT.incrementAndGet();     // 겹치지 않아요
    private final Instant startedAt = Instant.parse("2026-05-18T00:00:37Z");
    private Instant returnedAt;

    public static RentalBuilder aRental() { return new RentalBuilder(); }

    public RentalBuilder returnedAfterFree(long seconds) {
        returnedAt = startedAt.plus(Duration.ofMinutes(60)).plusSeconds(seconds);
        return this;
    }

    public Rental build() { return new Rental(id, "U1", startedAt, Duration.ofMinutes(60), returnedAt); }
}
// #endregion
