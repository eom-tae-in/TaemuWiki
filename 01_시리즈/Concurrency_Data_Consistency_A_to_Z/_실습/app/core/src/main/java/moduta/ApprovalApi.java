package moduta;

import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** 승인 API. 회원은 실습이라 머리글로 받아요. 실제로는 로그인 토큰에서 꺼내고, 손님이 보낸 이름을 믿지 않아요. */
@RestController
@RequestMapping("/tenants/{tenantId}")
class ApprovalApi {
    record Body(String bikeId) { }
    private final ApprovalFlow flow;
    ApprovalApi(ApprovalFlow flow) { this.flow = flow; }

    // #region api
    @PostMapping("/approvals")
    ResponseEntity<Approved> approve(@PathVariable String tenantId,
            @RequestHeader("X-Rider") String riderId,
            @RequestHeader("Idempotency-Key") String key,
            @RequestBody Body body) {
        var done = flow.approve(new Approve(tenantId, riderId, key, body.bikeId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(done);
    }

    /** 이 키로 보낸 명령이 어떻게 됐나요? */
    @GetMapping("/commands/{key}")
    CommandStatus find(@PathVariable String tenantId,
            @RequestHeader("X-Rider") String riderId, @PathVariable String key) {
        return flow.find(tenantId, riderId, key);
    }
    // #endregion

    @ExceptionHandler
    ResponseEntity<Map<String, String>> refused(Refused e) {
        var status = switch (e.reason) {
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NO_SUCH_BIKE -> HttpStatus.NOT_FOUND;
            case BIKE_UNAVAILABLE, BIKE_CHANGED, KEY_REUSED -> HttpStatus.CONFLICT;
        };
        return ResponseEntity.status(status).body(Map.of("code", e.reason.name()));
    }
    @ExceptionHandler
    ResponseEntity<Map<String, String>> inProgress(InProgress e) { return later(HttpStatus.CONFLICT, "1", "IN_PROGRESS"); }
    @ExceptionHandler
    ResponseEntity<Map<String, String>> tryAgain(TryAgain e) { return later(HttpStatus.SERVICE_UNAVAILABLE, "1", "TRY_AGAIN"); }
    @ExceptionHandler
    ResponseEntity<Map<String, String>> unknown(OutcomeUnknown e) { return later(HttpStatus.SERVICE_UNAVAILABLE, "2", "OUTCOME_UNKNOWN"); }
    /** 거절이 아니라 "나중에 같은 키로 다시"예요. */
    private static ResponseEntity<Map<String, String>> later(HttpStatus status, String seconds, String code) {
        return ResponseEntity.status(status).header(HttpHeaders.RETRY_AFTER, seconds).body(Map.of("code", code));
    }
}
