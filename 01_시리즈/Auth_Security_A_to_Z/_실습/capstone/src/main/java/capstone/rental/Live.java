package capstone.rental;

import capstone.contract.Contract;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 이어진 연결과 푸시 기기. 끝났다는 알림이 오면 토큰, 연결, 기기를 함께 끊어요. */
@RestController
class Live {
    private record Line(SseEmitter out, long until) { }
    private final JdbcTemplate db; private final JwtDecoder events;
    private final Map<String, List<Line>> lines = new ConcurrentHashMap<>();

    Live(JdbcTemplate db, JWKSource<SecurityContext> keys, @Value("${ride.auth-url}") String auth) {
        this.db = db;
        // #region event
        var d = NimbusJwtDecoder.withJwkSource(keys)
                .jwtProcessorCustomizer(p -> p.setJWSTypeVerifier((t, c) -> { }))
                .build();
        d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTypeValidator(Contract.EVENT_TYPE),     // 액세스 토큰은 안 돼요
                new JwtTimestampValidator(), new JwtIssuerValidator(auth),
                new JwtClaimValidator<List<String>>("aud",
                        a -> a != null && a.contains(Contract.API))));
        // #endregion
        events = d;
    }

    // #region receive
    @PostMapping("/internal/events")
    ResponseEntity<Void> receive(@RequestBody String token) {
        List<String> ended;
        try { ended = events.decode(token).getClaimAsStringList(Contract.ENDED); }
        catch (BadJwtException e) { return ResponseEntity.status(401).build(); }
        for (String sid : ended) {
            if (sid.isBlank()) continue;
            db.update("MERGE INTO cut (sid) KEY (sid) VALUES (?)", sid);
            db.update("DELETE FROM push_device WHERE sid = ?", sid);
            Optional.ofNullable(lines.remove(sid)).orElse(List.of())
                    .forEach(l -> l.out().complete());
        }
        return ResponseEntity.accepted().build();       // 두 번 와도 결과가 같아요
    }
    // #endregion

    @PutMapping("/me/push-device") void device(@RequestBody Map<String, String> body, @AuthenticationPrincipal Jwt who) { db.update("MERGE INTO push_device (sid, member, token) KEY (sid) VALUES (?, ?, ?)", who.getClaimAsString(Contract.SID), who.getSubject(), body.get("token")); }
    @GetMapping(value = "/me/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE) SseEmitter stream(@AuthenticationPrincipal Jwt who) throws Exception {
        var out = new SseEmitter(0L); String sid = who.getClaimAsString(Contract.SID); lines.computeIfAbsent(sid, s -> new CopyOnWriteArrayList<>()).add(new Line(out, who.getExpiresAt().toEpochMilli())); out.send(SseEmitter.event().data("open")); return out;
    }
    /** 알림을 놓쳐도 토큰이 끝나면 연결도 끝나요. */
    @Scheduled(fixedDelay = 200) void beat() {
        lines.values().forEach(all -> all.removeIf(l -> { try { if (l.until() < System.currentTimeMillis()) { l.out().complete(); return true; } l.out().send(SseEmitter.event().comment("beat")); return false; } catch (Exception e) { l.out().completeWithError(e); return true; } }));
    }
}
