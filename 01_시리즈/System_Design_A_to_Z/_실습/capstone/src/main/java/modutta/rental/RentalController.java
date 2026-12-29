package modutta.rental;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import modutta.shared.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1")
class RentalController {
    private final RentalService service;
    RentalController(RentalService service) { this.service = service; }

    record Ask(String bikeId) {}
    record Accepted(String rideId, String bikeId, String decision, String statusUrl) {}
    record Status(String rideId, String bikeId, String state, OffsetDateTime stateSince, OffsetDateTime checkedAt, List<String> nextActions) {}

    // #region ask
    @PostMapping("/ride-intents")
    ResponseEntity<Accepted> ask(Caller who,
            @RequestHeader("Idempotency-Key") String key, @RequestBody Ask ask) {
        var d = service.hold(who, key, ask.bikeId());   // 저장(커밋)까지 끝나고 돌아와요
        if (d.rideId() == null) throw new Problem(HttpStatus.CONFLICT,
            "bike-already-held", "방금 다른 분이 확보했어요", "FIND_ANOTHER_BIKE");
        String ride = "R" + d.rideId();
        var where = URI.create("/v1/ride-intents/" + ride);
        return ResponseEntity.accepted().location(where)
            .body(new Accepted(ride, ask.bikeId(), "HELD", where.toString()));
    }
    // #endregion

    // #region status
    @GetMapping("/ride-intents/{id}")
    ResponseEntity<Status> status(Caller who, @PathVariable String id) {
        var r = service.find(who, id).orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND,
            "ride-not-found", "그런 대여가 없어요", "CHECK_MY_RIDES"));   // 남의 것도 똑같이
        var answer = ResponseEntity.ok().cacheControl(CacheControl.noStore());
        if (r.state().waiting()) answer.header("Retry-After", "2");   // 언제 다시 물을지
        return answer.body(new Status(id, r.bikeId(), r.state().name(),
            r.changedAt(), OffsetDateTime.now(), r.state().next()));
    }
    // #endregion

    @PostMapping("/rides/{id}/return")
    ResponseEntity<Void> giveBack(Caller who, @PathVariable String id) {
        service.askReturn(who, id);
        return ResponseEntity.accepted().location(URI.create("/v1/ride-intents/" + id)).build();
    }
}
