package ch04.split;

import java.time.Instant;

/** 보상이 바꾸는 것: 몇 점인가. */
public class ReturnPoints {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    public int of(Instant at) { return at.isBefore(CUT) ? 200 : 300; }
}
