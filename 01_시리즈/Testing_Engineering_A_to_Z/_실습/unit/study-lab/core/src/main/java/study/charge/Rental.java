package study.charge;

import java.time.Duration;
import java.time.Instant;

/** 대여 한 건. 반납을 아직 모르면 returnedAt이 null이에요. */
public record Rental(String id, String user, Instant startedAt, Duration free, Instant returnedAt) {
    public Rental {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("대여 번호가 없어요");
        if (returnedAt != null && returnedAt.isBefore(startedAt))
            throw new IllegalArgumentException("반납이 대여보다 빨라요: " + id);
    }

    public Instant freeUntil() { return startedAt.plus(free); }
}
