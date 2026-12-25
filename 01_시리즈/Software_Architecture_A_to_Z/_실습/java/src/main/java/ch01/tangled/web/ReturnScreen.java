package ch01.tangled.web;

import java.time.Instant;

public class ReturnScreen {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    public String message(String tenant, Instant at) {
        return (at.isBefore(CUT) ? 200 : 300) + "점이 쌓여요";
    }
}
