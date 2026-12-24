package bike.web;

import bike.Bike;
import bike.approval.*;
import bike.view.BikeView;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 자전거 한 대의 조회와 승인. 실습이라 사람을 머리글로 받아요. 운영에서는 로그인한 세션에서 꺼내요(43장). */
@RestController
@RequestMapping("/{tenant}")
public class RideController {
    public record Ask(String bike) { }
    public record Back(String bike, int version) { }
    private final ApprovalService rides; private final BikeView view;
    public RideController(ApprovalService rides, BikeView view) { this.rides = rides; this.view = view; }

    @GetMapping("/bikes/{bike}")
    public ResponseEntity<Bike> look(@PathVariable String tenant, @PathVariable String bike) { return ResponseEntity.ofNullable(view.look(tenant, bike)); }

    // #region approve
    @PostMapping("/approvals")
    public ResponseEntity<Answer> approve(@PathVariable String tenant,
            @RequestHeader("X-Rider") String rider,
            @RequestHeader("Idempotency-Key") String key, @RequestBody Ask ask) {
        var a = rides.answer(new ApprovalService.Command(tenant, rider, key, ask.bike()));
        return ResponseEntity.status(a.status()).body(a);
    }
    // #endregion

    @PostMapping("/returns")
    public ResponseEntity<Integer> giveBack(@PathVariable String tenant, @RequestBody Back back) {
        Integer version = rides.giveBack(tenant, back.bike(), back.version());
        return version == null ? ResponseEntity.status(409).build() : ResponseEntity.ok(version);
    }
}
