package capstone.auth;

import jakarta.servlet.http.*;
import java.security.Principal;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.*;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 로그인한 본인이 자기 기기와 연결을 다루는 문. 세션으로 들어와요. */
@RestController
class AccountApi {
    private final JdbcTemplate db; private final Logins logins; private final PasswordEncoder encoder; private final Social social; private final UserDetailsService people; private final KeyBook keys; private final Outbox outbox;
    AccountApi(JdbcTemplate db, Logins l, PasswordEncoder e, Social s, UserDetailsService p, KeyBook k, Outbox o) { this.db = db; logins = l; encoder = e; social = s; people = p; keys = k; outbox = o; }

    record Device(String sid, String app, String device, String startedAt) { }
    record Again(String password) { }
    record Link(String idToken, String password) { }

    // #region again
    /** 되돌리기 어려운 일 앞에서 비밀번호를 다시 물어요. */
    private void again(Principal me, String password) {
        String saved = db.queryForObject("SELECT secret FROM member WHERE id = ?",
                String.class, me.getName());
        if (password == null || !encoder.matches(password, saved))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
    // #endregion

    @GetMapping("/me/devices") List<Device> devices(Principal me) {
        return db.query("SELECT sid, client, device, started_at FROM login WHERE member = ? AND ended_at IS NULL ORDER BY started_at", (r, n) -> new Device(r.getString(1), r.getString(2), r.getString(3), r.getString(4)), me.getName());
    }
    // #region devices
    /** 기기 하나. 남의 sid를 보내면 없는 것과 똑같이 404예요. */
    @PostMapping("/me/devices/{sid}/end")
    void endOne(Principal me, @PathVariable String sid, @RequestBody Again body) {
        again(me, body.password());
        if (!logins.open(me.getName()).contains(sid))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        logins.end(List.of(sid), "본인이 기기를 끊음");
        audit(me, "DEVICE_END", sid);
    }
    @PostMapping("/me/end-all")
    void endAll(Principal me, @RequestBody Again body) {
        again(me, body.password());
        logins.end(logins.open(me.getName()), "모든 기기를 끊음");
        audit(me, "ALL_END", me.getName());
    }
    // #endregion
    @PostMapping("/me/password") void change(Principal me, @RequestBody Map<String, String> body) {
        again(me, body.get("password"));
        String next = body.get("next");
        if (next == null || next.length() < 15) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        db.update("UPDATE member SET secret = ? WHERE id = ?", encoder.encode(next), me.getName());
        logins.end(logins.open(me.getName()), "비밀번호를 바꿈");
        audit(me, "PASSWORD", me.getName());
    }

    /** 이미 로그인한 회원이 외부 계정을 더해요. 외부 계정의 통제는 ID 토큰으로, 내 계정의 통제는 비밀번호로 확인해요. */
    @PostMapping("/me/links") ResponseEntity<String> link(Principal me, @RequestBody Link body) {
        again(me, body.password());
        var who = social.verify(body.idToken());
        String result = social.link(who, me.getName());
        audit(me, "LINK_" + (result.equals("OK") ? "OK" : "REFUSED"), who.getIssuer() + " 연결");
        return result.equals("OK") ? ResponseEntity.ok("연결함") : ResponseEntity.status(409).body(result);
    }

    @PostMapping("/me/links/end") void unlink(Principal me, @RequestBody Link body) {
        again(me, body.password());
        if (!social.unlink(social.verify(body.idToken()), me.getName())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        audit(me, "LINK_END", "외부 계정");
    }

    // #region social
    /** 외부 계정으로 로그인. 이메일이 같아도 저절로 합치지 않아요. */
    @PostMapping("/social/login")
    ResponseEntity<String> social(@RequestBody Link body, HttpServletRequest q,
                                  HttpServletResponse r) {
        var who = social.verify(body.idToken());
        String member = social.memberOf(who);
        if (member != null) {
            signIn(people.loadUserByUsername(member), q, r);
            return ResponseEntity.ok("로그인함");
        }
        return social.someoneUses(who.getClaimAsString("email"))
                ? ResponseEntity.status(409).body("기존 계정으로 로그인해서 연결해 주세요")
                : ResponseEntity.status(404).body("가입이 필요해요");
    }
    // #endregion
    private static void signIn(UserDetails user, HttpServletRequest q, HttpServletResponse r) {
        if (!user.isEnabled()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        q.getSession(); q.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext(); context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
        new HttpSessionSecurityContextRepository().saveContext(context, q, r);
    }

    // ---- 운영 담당 ----
    @PostMapping("/ops/keys/replace") String replace(Principal me, @RequestBody Again body) throws Exception { again(me, body.password()); keys.replaceNow(); audit(me, "KEY_REPLACE", keys.current()); return keys.current(); }
    @PostMapping("/ops/keys/rotate") String rotate(Principal me, @RequestBody Again body) throws Exception { again(me, body.password()); keys.rotate(); audit(me, "KEY_ROTATE", keys.current()); return keys.current(); }
    /** 시험용. 알림 보내기를 멈춰서 늦게 도착하는 상황을 만들어요. */
    @PostMapping("/ops/delivery/{on}") void delivery(@PathVariable boolean on) { outbox.on = on; }
    private void audit(Principal me, String what, String target) { db.update("INSERT INTO audit (who, what, target) VALUES (?, ?, ?)", me.getName(), what, target); }
}
