package ride;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 대여 API. 숨겨야 하는 것과 없는 것은 똑같이 404예요. */
@RestController
@RequestMapping("/api/tenants/{tenant}/rentals/{id}")
public class RentalApi {
    private final Rentals rentals;
    public RentalApi(Rentals rentals) { this.rentals = rentals; }

    @GetMapping
    public ResponseEntity<Rentals.View> read(@PathVariable String tenant, @PathVariable String id) {
        return ResponseEntity.of(rentals.read(tenant, id));
    }

    @PostMapping("/return-requests")
    public ResponseEntity<Void> request(@PathVariable String tenant, @PathVariable String id) {
        return rentals.requestReturn(tenant, id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
