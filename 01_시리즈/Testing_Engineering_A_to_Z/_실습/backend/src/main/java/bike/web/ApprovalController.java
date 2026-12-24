package bike.web;

import bike.approval.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
public class ApprovalController {
    private final ApprovalDesk desk;
    public ApprovalController(ApprovalDesk desk) { this.desk = desk; }

    public record Request(@NotBlank @Size(max = 24) String bikeId) {}
    public record Response(String approvalId, String bikeId, int heldVersion, String state) {}

    // #region post
    @PostMapping(path = "/tenants/{tenant}/approvals", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Response approve(@PathVariable String tenant, Principal rider,
                     @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64) String key,
                     @Valid @RequestBody Request body) {
        Approval a = desk.approve(new ApproveCommand(tenant, rider.getName(), key, body.bikeId()));
        return new Response(a.number(), a.bikeNumber(), a.heldVersion(), "HELD");
    }
    // #endregion
}
