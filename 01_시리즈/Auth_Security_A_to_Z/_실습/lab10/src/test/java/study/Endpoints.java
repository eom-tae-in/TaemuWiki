package study;

import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
class Endpoints {
    private final Rentals rentals;
    Endpoints(Rentals rentals) { this.rentals = rentals; }

    @GetMapping("/api/tenants/{tenant}/rentals/{id}")
    ResponseEntity<Rentals.View> read(@PathVariable String tenant, @PathVariable String id) {
        return ResponseEntity.of(rentals.read(tenant, id));
    }

    @PostMapping("/api/tenants/{tenant}/rentals/{id}/return-requests")
    ResponseEntity<Void> request(@PathVariable String tenant, @PathVariable String id) {
        return rentals.requestReturn(tenant, id) ? ResponseEntity.noContent().build()
                                                 : ResponseEntity.notFound().build();
    }

    @GetMapping("/portal/csrf")
    String csrf(CsrfToken token) { return token.getToken(); }

    @GetMapping("/portal")
    String portal() { return "signed-in"; }

    @PostMapping("/portal/notice")
    String notice() { return "accepted"; }
}
