package ch17.in;

import ch17.app.ReturnRental;
import java.time.Instant;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

//#region web
@RestController
public class ReturnController {
    public record Body(Instant returnedAt) { }

    private final ReturnRental returns;
    public ReturnController(ReturnRental returns) { this.returns = returns; }

    @PutMapping("/tenants/{tenant}/rentals/{id}/return")
    ResponseEntity<?> close(@PathVariable String tenant,
                            @PathVariable String id, @RequestBody Body body) {
        return switch (returns.close(tenant, id, body.returnedAt())) {
            case CLOSED, SAME -> ResponseEntity.ok().build();
            case NOT_FOUND -> problem(404, "없는 대여예요");
            case CONFLICT -> problem(409, "다른 시각에 이미 반납했어요");
        };
    }
//#endregion
    private static ResponseEntity<?> problem(int status, String title) {
        var p = ProblemDetail.forStatus(status); p.setTitle(title);
        return ResponseEntity.status(status).body(p);
    }
}
