package shop.good.domain;

import java.time.Instant;

public record Order(String id, long amount, Instant createdAt) { }
