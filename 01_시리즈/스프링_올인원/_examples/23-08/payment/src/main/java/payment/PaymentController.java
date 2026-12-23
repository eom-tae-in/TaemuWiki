package payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/payments")
class PaymentController {
    private final PaymentStore payments;

    PaymentController(PaymentStore payments) {
        this.payments = payments;
    }

    @PutMapping("/card")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void registerCard(@AuthenticationPrincipal Jwt token, @Valid @RequestBody CardRequest request) {
        payments.registerCard(memberId(token), request.billingKey());
    }

    @GetMapping("/{orderId}")
    PaymentView one(@AuthenticationPrincipal Jwt token, @PathVariable long orderId) {
        return payments.find(orderId, memberId(token)).map(p -> new PaymentView(p.orderId(), p.amount(), p.status(), p.reason()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "결제 없음: " + orderId));
    }

    private static long memberId(Jwt token) {
        return Long.parseLong(token.getSubject());
    }

    record CardRequest(@NotBlank @Size(max = 100) String billingKey) {
    }

    record PaymentView(long orderId, int amount, Payment.Status status, String reason) {
    }
}
