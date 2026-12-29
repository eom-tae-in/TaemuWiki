package pebble;

import java.util.Map;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class RentalController {
    record Body(String bike_id) {}
    private static final Map<String, String> USERS = Map.of("Bearer demo-u1", "U1", "Bearer demo-u2", "U2");   // 실습용. 실제로는 Spring Security로 토큰을 검증해요
    private static final Map<String, Set<String>> REGIONS = Map.of("U1", Set.of("A"), "U2", Set.of("A"));

    private final RentalService rentals;
    RentalController(RentalService rentals) { this.rentals = rentals; }

    // region controller
    @PostMapping("/v1/tenants/{tenant}/rental-approvals")
    ResponseEntity<?> approve(@PathVariable String tenant, @RequestBody Body body,
                              @RequestHeader("Authorization") String token, @RequestHeader("Idempotency-Key") String key) {
        String user = USERS.get(token);
        if (user == null) return error(401, "LOGIN_REQUIRED");
        if (!REGIONS.get(user).contains(tenant)) return error(403, "FORBIDDEN");          // 트랜잭션을 열기 전에 막아요
        return ResponseEntity.status(201).body(rentals.approve(tenant, user, key, body.bike_id()));   // 여기로 돌아왔다면 커밋은 끝났어요
    }
    @ExceptionHandler
    ResponseEntity<?> refused(RentalService.Refused e) {
        var r = ResponseEntity.status(409);
        if (e.getMessage().equals("IN_PROGRESS")) r.header("Retry-After", "1");
        return r.body(Map.of("error", e.getMessage()));
    }
    // endregion

    private static ResponseEntity<?> error(int status, String code) { return ResponseEntity.status(status).body(Map.of("error", code)); }
}
