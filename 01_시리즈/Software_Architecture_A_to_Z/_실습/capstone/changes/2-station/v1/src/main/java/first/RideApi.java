package first;

import java.time.Instant;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** 이용자, 장치, 운영자의 문. */
@RestController
class RideApi {
    record Rent(String bike) { }
    record GiveBack(Instant lockedAt, String station) { }
    record Found(String station, String why) { }
    record DeviceResult(String tenant, String command, String outcome) { }
    record Region(String state, String why) { }
    record Shown(String station, List<String> bikes, Instant observedAt, String note) { }
    record Money(String status, int balance, List<RideService.Item> items) { }
    record Cases(List<Object> pending, List<Object> held, List<String> needStation, List<RideService.Action> actions) { }

    private final RideService rides; private final LabClock clock;
    RideApi(RideService rides, LabClock clock) { this.rides = rides; this.clock = clock; }

    @GetMapping("/tenants/{t}/stations/{s}")
    Shown station(@PathVariable String t, @PathVariable String s) {
        return new Shown(s, rides.bikes(t, s), clock.now(), "보인다고 빌린 것은 아니에요. 요청이 받아들여져야 내 것이에요");
    }
    @PostMapping("/tenants/{t}/rentals")
    ResponseEntity<Object> rent(@PathVariable String t, @RequestHeader(value = "Authorization", required = false) String auth, @RequestHeader("Idempotency-Key") String key, @RequestBody Rent body) {
        var who = Who.of(auth, t);
        return ResponseEntity.accepted().body(show(t, rides.rent(t, who.rider(), key, body.bike())));
    }
    @PostMapping("/device/results")
    Object device(@RequestBody DeviceResult r) { return show(r.tenant(), rides.deviceSaid(r.tenant(), r.command(), r.outcome())); }

    @GetMapping("/tenants/{t}/rentals/{id}")
    Object see(@PathVariable String t, @PathVariable String id, @RequestHeader(value = "Authorization", required = false) String auth) { return show(t, rides.see(t, Who.of(auth, t).rider(), id)); }

    @PostMapping("/tenants/{t}/rentals/{id}/returns")
    Object giveBack(@PathVariable String t, @PathVariable String id, @RequestHeader(value = "Authorization", required = false) String auth, @RequestBody GiveBack body) {
        return show(t, rides.giveBack(t, Who.of(auth, t).rider(), id, body.lockedAt(), body.station()));
    }
    @GetMapping("/tenants/{t}/me/rewards")
    Object rewards(@PathVariable String t, @RequestHeader(value = "Authorization", required = false) String auth) {
        var items = rides.items(t, Who.of(auth, t).rider());
        return new Money("OK", items.stream().mapToInt(RideService.Item::points).sum(), items);
    }
    @PostMapping("/ops/tenants/{t}/region")
    void region(@PathVariable String t, @RequestHeader(value = "Authorization", required = false) String auth, @RequestBody Region r) { rides.region(t, r.state(), Who.ops(auth, t).rider(), r.why()); }

    @GetMapping("/ops/tenants/{t}/cases")
    Object cases(@PathVariable String t, @RequestHeader(value = "Authorization", required = false) String auth) { Who.ops(auth, t); return new Cases(List.of(), List.of(), rides.needStation(t), rides.actions(t)); }

    @PostMapping("/ops/tenants/{t}/rentals/{r}/station")
    void station(@PathVariable String t, @PathVariable String r, @RequestHeader(value = "Authorization", required = false) String auth, @RequestBody Found f) { rides.found(t, r, f.station(), Who.ops(auth, t).rider(), f.why()); }

    private Map<String, Object> show(String tenant, RideService.Rental r) {
        var out = new LinkedHashMap<String, Object>();
        out.put("rental", r.rental()); out.put("command", r.command()); out.put("bike", r.bike()); out.put("status", r.state()); out.put("asOf", clock.now());
        if (r.returnedAt() != null) { out.put("returnedAt", r.returnedAt()); out.put("station", r.station()); out.put("reward", rides.reward(tenant, r.rental())); }
        return out;
    }

    //#region refuse
    @ExceptionHandler
    ResponseEntity<ProblemDetail> refuse(Refused e) {
        var p = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(e.status), e.getMessage());
        p.setProperty("code", e.code);
        p.setProperty("retry", e.retry);
        return ResponseEntity.status(e.status).body(p);
    }
    //#endregion
    @ExceptionHandler
    ResponseEntity<ProblemDetail> broken(IllegalStateException e) {
        var p = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "잠시 뒤 같은 요청을 다시 해 주세요"); p.setProperty("code", "TRY_LATER"); p.setProperty("retry", Refused.Retry.SAME_REQUEST_OK);
        return ResponseEntity.status(500).body(p);
    }
    // ---- 실습용 문. 진짜 앱에는 없어야 해요 ----
    @PostMapping("/lab/reset") void reset() { rides.reset(); }
    @PostMapping("/lab/clock") void clock(@RequestBody Map<String, Instant> b) { clock.set(b.get("now")); }
    @PostMapping("/lab/faults") void faults(@RequestBody Map<String, String> b) { rides.breakRewards("down".equals(b.get("rewards"))); }
}
