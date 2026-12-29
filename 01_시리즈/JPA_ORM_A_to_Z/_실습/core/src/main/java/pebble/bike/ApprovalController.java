package pebble.bike;

import pebble.auth.Rider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ApprovalController {

    private final ApprovalService approvals;

    ApprovalController(ApprovalService approvals) { this.approvals = approvals; }

    // #region controller
    @PostMapping("/tenants/{tenantId}/bikes/{bikeId}/approvals")
    @ResponseStatus(HttpStatus.CREATED)   // 재전송에도 처음과 같은 201을 돌려줘요
    Approved approve(Rider rider, @PathVariable String tenantId,
                     @PathVariable String bikeId,
                     @RequestHeader("Idempotency-Key") String key) {
        return approvals.approve(
                new ApproveCommand(rider, tenantId, bikeId, key));
    }
    // #endregion
}
