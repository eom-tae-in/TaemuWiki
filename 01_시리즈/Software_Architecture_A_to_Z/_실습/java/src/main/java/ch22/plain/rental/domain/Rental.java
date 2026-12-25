package ch22.plain.rental.domain;

/** 하위 패키지에서 쓰려고 public이지만, 모듈 밖에 보이려는 것은 아니에요. */
public record Rental(String id, java.time.Instant returnedAt) { }
