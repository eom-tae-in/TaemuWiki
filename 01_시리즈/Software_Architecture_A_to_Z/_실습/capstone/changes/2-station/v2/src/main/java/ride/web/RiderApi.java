package ride.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.*;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ride.login.Who;
import ride.rental.*;
import ride.rental.Rides.*;
import ride.rewards.MyRewards;

/** 이용자의 앱이 부르는 문. 대여의 답과 보상의 답을 모아 한 화면으로 만들어요. */
@RestController
@RequestMapping("/tenants/{t}")
class RiderApi {
    record Rent(String bike) { }
    record GiveBack(Instant lockedAt, String station) { }
    @JsonInclude(JsonInclude.Include.NON_NULL) record Reward(String status, Integer points, String policy) { }
    static final String AUTH = "Authorization";

    private final Rides rides; private final MyRewards rewards; private final PendingReturns pending; private final InstantSource clock;
    RiderApi(Rides rides, MyRewards rewards, PendingReturns pending, InstantSource clock) { this.rides = rides; this.rewards = rewards; this.pending = pending; this.clock = clock; }

    @PostMapping("/rentals")
    ResponseEntity<Object> rent(@PathVariable String t, @RequestHeader(value = AUTH, required = false) String auth, @RequestHeader("Idempotency-Key") String key, @RequestBody Rent body) {
        return ResponseEntity.accepted().body(screen(t, rides.request(t, Who.rider(auth, t).name(), key, body.bike())));
    }
    @GetMapping("/rentals/{id}")
    Object see(@PathVariable String t, @PathVariable String id, @RequestHeader(value = AUTH, required = false) String auth) { return screen(t, rides.see(t, Who.rider(auth, t).name(), id)); }

    @PostMapping("/rentals/{id}/returns")
    Object giveBack(@PathVariable String t, @PathVariable String id, @RequestHeader(value = AUTH, required = false) String auth, @RequestBody GiveBack body) {
        return screen(t, rides.giveBack(t, Who.rider(auth, t).name(), id, body.lockedAt(), body.station()));
    }
    @GetMapping("/me/rewards")
    Object rewards(@PathVariable String t, @RequestHeader(value = AUTH, required = false) String auth) {
        var s = rewards.of(t, Who.rider(auth, t).name());
        var out = new LinkedHashMap<String, Object>(); out.put("status", s.complete() ? "OK" : "CHECKING"); out.put("balance", s.balance()); out.put("items", s.items());
        return out;
    }

    private Map<String, Object> screen(String t, Ride r) {
        var out = new LinkedHashMap<String, Object>();
        out.put("rental", r.rental()); out.put("command", r.command()); out.put("bike", r.bike()); out.put("status", r.state()); out.put("asOf", clock.instant());
        if (r.state() == State.RETURNED) { out.put("returnedAt", r.returnedAt()); out.put("station", r.station()); out.put("reward", reward(t, r.rental())); }
        return out;
    }
    //#region reward
    /** 반납의 결과와 지급의 결과는 다른 말이에요. */
    private Reward reward(String t, String rental) {
        var paid = rewards.paidFor(t, rental);
        if (paid.isPresent())
            return new Reward("PAID", paid.get().points(),
                    paid.get().policy());
        var unpaid = rewards.unpaidFor(t, rental);
        if (unpaid.isPresent())
            return new Reward(unpaid.get().why().name(), null,
                    unpaid.get().policy());
        boolean held = pending.open(t).stream().anyMatch(w ->
                w.event().rentalId().equals(rental)
                        && w.state() == PendingReturns.State.HELD);
        return new Reward(held ? "REVIEW" : "PENDING", null, null);
    }
    //#endregion
}
