package ride.ops;

import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import ride.login.Who;
import ride.rental.*;
import ride.rental.PendingReturns.Waiting;
import ride.rewards.MyRewards;

/** 운영자의 문. 자기 지역만 보고, 손으로 한 일은 하기 전에 까닭부터 적어요. */
@RestController
@RequestMapping("/ops/tenants/{t}")
class OpsDesk {
    record Region(String state, String why) { }
    record Decision(String why) { }
    record Cases(List<Object> pending, List<Object> held, List<String> needStation, List<OpsLog.Action> actions) { }
    record Found(String station, String why) { }
    static final String AUTH = "Authorization";

    private final RegionSwitch region; private final PendingReturns pending; private final OpsLog log; private final MyRewards rewards; private final StationEvidence evidence;
    OpsDesk(RegionSwitch region, PendingReturns pending, OpsLog log, MyRewards rewards, StationEvidence evidence) { this.region = region; this.pending = pending; this.log = log; this.rewards = rewards; this.evidence = evidence; }

    @PostMapping("/region") void region(@PathVariable String t, @RequestHeader(value = AUTH, required = false) String auth, @RequestBody Region r) {
        log.write(Who.operator(auth, t), "지역 " + r.state(), r.why());
        region.set(t, r.state().equals("OPEN"));
    }
    @GetMapping("/cases") Object cases(@PathVariable String t, @RequestHeader(value = AUTH, required = false) String auth) {
        Who.operator(auth, t);
        var all = pending.open(t);
        return new Cases(all.stream().filter(w -> w.state() == PendingReturns.State.WAITING).<Object>map(OpsDesk::line).toList(),
                all.stream().filter(w -> w.state() == PendingReturns.State.HELD).<Object>map(OpsDesk::line).toList(),
                rewards.needStation(t).stream().map(MyRewards.Decision::rental).toList(), log.of(t));
    }
    /** 고친 뒤 다시 보내 보기. 지우는 단추는 없어요. */
    @PostMapping("/held/{event}") void held(@PathVariable String t, @PathVariable String event, @RequestHeader(value = AUTH, required = false) String auth, @RequestBody Decision d) {
        log.write(Who.operator(auth, t), event + " 다시 보내기", d.why());
        pending.release(t, event);
    }
    /** 카메라 기록 같은 증거로 대여소를 찾았을 때. 금액은 운영자가 정하지 않아요. */
    @PostMapping("/rentals/{r}/station") void station(@PathVariable String t, @PathVariable String r, @RequestHeader(value = AUTH, required = false) String auth, @RequestBody Found f) {
        log.write(Who.operator(auth, t), r + "의 대여소는 " + f.station(), f.why());
        evidence.found(t, r, f.station());
    }
    private static Map<String, Object> line(Waiting w) {
        var out = new LinkedHashMap<String, Object>(); out.put("event", w.event().eventId()); out.put("rental", w.event().rentalId()); out.put("rider", w.event().rider());
        out.put("ageSeconds", Duration.between(w.queuedAt(), Instant.now()).toSeconds()); out.put("attempts", w.attempts()); out.put("lastError", w.lastError());
        return out;
    }
}
