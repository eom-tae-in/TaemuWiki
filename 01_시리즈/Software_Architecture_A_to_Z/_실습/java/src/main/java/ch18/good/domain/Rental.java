package ch18.good.domain;

import java.time.Instant;

public record Rental(String id, Instant closedAt) {
    public Rental close(Instant at) {
        if (closedAt != null && !closedAt.equals(at)) throw new IllegalStateException("다른 시각에 이미 반납함");
        return new Rental(id, at);
    }
}
