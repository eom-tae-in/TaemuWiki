package capstone.rental;

import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 기사의 재배치 일과 운영자의 한시 위임. */
@RestController
class StaffApi {
    private final JdbcTemplate db; private final Policy policy; private final TransactionTemplate tx;
    StaffApi(JdbcTemplate db, Policy p, TransactionTemplate tx) { this.db = db; policy = p; this.tx = tx; }
    record Job(String region, String id, String bike, String to) { }
    record Wish(String region, String purpose, int minutes) { }

    @GetMapping("/jobs") List<Job> jobs(@AuthenticationPrincipal Jwt who) { return db.query("SELECT region, id, bike, to_place FROM job WHERE tech = ? AND NOT done AND until_at > CURRENT_TIMESTAMP ORDER BY 1, 2", (r, n) -> new Job(r.getString(1), r.getString(2), r.getString(3), r.getString(4)), who.getSubject()); }
    // #region job
    /** 역할이 아니라 배정이 근거예요. 기한이 지나면 같은 기사도 못 해요. */
    @PostMapping("/jobs/{region}/{id}/done")
    void done(@PathVariable String region, @PathVariable String id,
              @AuthenticationPrincipal Jwt who) {
        int won = tx.execute(t -> {
            int n = db.update("UPDATE job SET done = TRUE WHERE region = ? "
                    + "AND id = ? AND tech = ? AND NOT done "
                    + "AND until_at > CURRENT_TIMESTAMP",
                    region, id, who.getSubject());
            if (n == 1) db.update("UPDATE bike SET place = (SELECT to_place FROM job "
                    + "WHERE region = ? AND id = ?) WHERE region = ? AND id = "
                    + "(SELECT bike FROM job WHERE region = ? AND id = ?)",
                    region, id, region, region, id);
            return n;
        });
        policy.audit(who.getSubject(), "JOB_DONE", region + "/" + id,
                won == 1 ? "OK" : "NOT_VISIBLE");
        if (won == 0) throw Policy.hidden();
    }
    // #endregion

    // #region delegate
    @PostMapping("/delegations")
    ResponseEntity<String> ask(@RequestBody Wish w,
                               @AuthenticationPrincipal Jwt who) {
        if (w.minutes() < 1 || w.minutes() > 60 || w.purpose() == null
                || w.purpose().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        String id = UUID.randomUUID().toString();
        db.update("INSERT INTO delegation (id, operator, region, purpose, "
                + "until_at) VALUES (?, ?, ?, ?, "
                + "DATEADD(MINUTE, ?, CURRENT_TIMESTAMP))",
                id, who.getSubject(), w.region(), w.purpose(), w.minutes());
        policy.audit(who.getSubject(), "DELEGATION_ASK", w.region(), "OK");
        return ResponseEntity.status(201).body(id);
    }
    /** 다른 운영자만, 방금 비밀번호를 넣은 사람만 승인해요. */
    @PostMapping("/delegations/{id}/approve")
    void approve(@PathVariable String id, @AuthenticationPrincipal Jwt who) {
        policy.fresh(who, 300);
        int won = db.update("UPDATE delegation SET approved_by = ? WHERE id = ? "
                + "AND approved_by IS NULL AND operator <> ? "
                + "AND until_at > CURRENT_TIMESTAMP",
                who.getSubject(), id, who.getSubject());
        policy.audit(who.getSubject(), "DELEGATION_APPROVE", id,
                won == 1 ? "OK" : "REFUSED");
        if (won == 0) throw Policy.hidden();
    }
    // #endregion
    @ExceptionHandler ResponseEntity<Void> again(Policy.NeedsLogin e) { return ResponseEntity.status(401).header("WWW-Authenticate", "Bearer error=\"insufficient_user_authentication\", max_age=\"" + e.seconds + "\"").build(); }
}
