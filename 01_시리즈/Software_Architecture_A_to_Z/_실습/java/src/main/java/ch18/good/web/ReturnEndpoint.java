package ch18.good.web;

import ch18.good.usecase.CloseRental;
import java.time.Instant;
import org.springframework.http.ResponseEntity;

public final class ReturnEndpoint {
    private final CloseRental useCase;
    public ReturnEndpoint(CloseRental useCase) { this.useCase = useCase; }
    public ResponseEntity<String> put(String id, String at) {
        return switch (useCase.close(id, Instant.parse(at))) { case CLOSED -> ResponseEntity.ok("반납됨"); case CONFLICT -> ResponseEntity.status(409).body("이미 반납함"); };
    }
}
