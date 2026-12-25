package ch01.gathered.reward;

import java.time.Instant;

/** 반납 한 번이 몇 점인지는 여기서만 정해요. */
public class ReturnPoints {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    public int of(String tenant, Instant at) {
        return at.isBefore(CUT) ? 200 : 300;
    }
}
