package ch23;

import java.time.Instant;

/** 산식은 모든 판이 같아요. */
public final class Policy {
    private Policy() { }
    public static int points(Instant at) { return at.isBefore(Instant.parse("2026-03-31T15:00:00Z")) ? 200 : 300; }
}
