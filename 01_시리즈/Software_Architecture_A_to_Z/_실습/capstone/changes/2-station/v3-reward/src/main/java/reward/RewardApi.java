package reward;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** 대여 앱이 부르는 문. 약속의 판은 본문의 schemaVersion이에요. 보상 정책의 v1, v2와 다른 말이에요. */
@RestController
class RewardApi {
    record Turn(boolean mine, int epoch, List<Ledger.Line> lines) { }
    private final Ledger ledger; private final Policy policy;
    private volatile String slowFor = ""; private final AtomicInteger loseAnswer = new AtomicInteger();
    RewardApi(Ledger ledger, Policy policy) { this.ledger = ledger; this.policy = policy; }

    @PostMapping("/returns") Ledger.Answer returned(@RequestBody Returned e) {
        if (e.schemaVersion() != 1 && e.schemaVersion() != 2) throw new Unreadable(e.schemaVersion());
        var answer = ledger.post(e);
        answerLate(e.rentalId());                       // 고장 넣기: 저장은 했는데 답이 늦어요
        return answer;
    }
    /** 계산만 해요. 아무것도 저장하지 않아요. */
    @PostMapping("/quotes") Policy.Decision quote(@RequestBody Returned e) { return policy.decide(e); }

    @PostMapping("/tenants/{t}/turn") List<Ledger.Line> turn(@PathVariable String t, @RequestBody Turn b) { return ledger.turn(t, b.mine(), b.epoch(), b.lines()); }
    @GetMapping("/tenants/{t}/wallets/{rider}/changes") List<Ledger.Line> changes(@PathVariable String t, @PathVariable String rider) { return ledger.changes(t, rider); }

    static class Unreadable extends RuntimeException { Unreadable(int v) { super("모르는 약속의 판이에요: " + v); } }
    @ExceptionHandler ResponseEntity<Object> conflict(Ledger.Conflict e) { return say(409, "CONFLICTING_FACT"); }
    @ExceptionHandler ResponseEntity<Object> notMine(Ledger.NotMyTurn e) { return say(423, "NOT_MY_TURN"); }
    @ExceptionHandler ResponseEntity<Object> unreadable(Unreadable e) { return say(422, "UNSUPPORTED_VERSION"); }
    @ExceptionHandler ResponseEntity<Object> older(Ledger.NeedsV2 e) { return say(422, "NEEDS_V2"); }
    private static ResponseEntity<Object> say(int status, String code) { return ResponseEntity.status(status).body(Map.of("code", code)); }

    // ---- 실습용 문 ----
    private void answerLate(String rental) {
        if (rental.equals(slowFor) || loseAnswer.getAndUpdate(n -> Math.max(0, n - 1)) > 0) try { Thread.sleep(700); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    @PostMapping("/lab/reset") void reset() { ledger.reset(); slowFor = ""; loseAnswer.set(0); }
    @PostMapping("/lab/faults") void faults(@RequestBody Map<String, String> b) { if (b.containsKey("slowFor")) slowFor = b.get("slowFor"); if (b.containsKey("loseAnswer")) loseAnswer.set(Integer.parseInt(b.get("loseAnswer"))); }
    @GetMapping("/lab/ledger/{t}") Object see(@PathVariable String t) { return Map.of("returns", ledger.here(t), "lines", ledger.lines(t)); }
}
