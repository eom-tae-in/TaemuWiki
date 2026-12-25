package ch18.bad.domain;

import java.time.Instant;

public record Rental(String id, Instant closedAt) { }
