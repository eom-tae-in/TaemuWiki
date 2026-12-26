package ch47;

import static kit.Kit.*;
import static ride.Ride.*;

import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.core.Ordered;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ride.*;

/** 나간 토큰을 막는 다섯 방법에 같은 일을 겪게 해요. 하나만 끊기, 사람을 통째로 끊기, 장부가 멈추기. */
public class FiveWays {
    static final JwtEncoder SIGN; static final JwtDecoder CHECK;
    static { try { RSAKey k = Keys.newKey(); SIGN = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(k))); var d = NimbusJwtDecoder.withPublicKey(k.toRSAPublicKey()).validateType(false).build(); d.setJwtValidator(new JwtTimestampValidator()); CHECK = d; } catch (Exception e) { throw new IllegalStateException(e); } }

    /** 여러 서버가 함께 보는 장부 흉내. 멈출 수 있어요. */
    static final class Ledger {
        final Set<String> cut = ConcurrentHashMap.newKeySet(); final Map<String, Instant> since = new ConcurrentHashMap<>(); final Map<String, Boolean> member = new ConcurrentHashMap<>(Map.of("u1", true)); volatile boolean down; final AtomicInteger asked = new AtomicInteger();
        <T> T ask(java.util.function.Supplier<T> q) { asked.incrementAndGet(); if (down) throw new IllegalStateException("장부가 멈춤"); return q.get(); }
    }
    static final Ledger BOOK = new Ledger();

    // #region ways
    /** 되는 토큰이면 참. 장부에 못 물어보면 예외가 나요. */
    static final Map<String, Predicate<Jwt>> WAYS = new LinkedHashMap<>();
    static {
        WAYS.put("기한만 기다리기", t -> true);
        WAYS.put("번호 차단 목록", t -> BOOK.ask(() ->
                !BOOK.cut.contains(t.getId())));
        WAYS.put("이 시각 뒤 것만", t -> BOOK.ask(() ->
                !t.getIssuedAt().isBefore(BOOK.since.getOrDefault(t.getSubject(),
                        Instant.EPOCH))));
        WAYS.put("업무 DB의 상태", t -> BOOK.ask(() ->
                BOOK.member.getOrDefault(t.getSubject(), false)));
    }
    // #endregion
    static { var kept = new ConcurrentHashMap<String, long[]>(); var ask = WAYS.get("업무 DB의 상태"); WAYS.put("상태를 1초 기억", t -> { long now = System.nanoTime(); long[] k = kept.get(t.getSubject()); if (k != null && now - k[1] < 1_000_000_000L) return k[0] == 1; boolean ok = ask.test(t); kept.put(t.getSubject(), new long[]{ok ? 1 : 0, now}); return ok; }); }

    @Boot @Import(Doors.class) static class App {
        @Bean SecurityFilterChain api(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(j -> j.decoder(CHECK))).build(); }
    }
    @RestController static class Doors {
        static Jwt me() { return (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal(); }
        @GetMapping("/{way}") ResponseEntity<String> one(@PathVariable int way) {
            try { return List.copyOf(WAYS.values()).get(way).test(me()) ? ResponseEntity.ok("R1") : ResponseEntity.status(401).build(); } catch (IllegalStateException e) { return ResponseEntity.status(503).build(); }
        }
        // #region policy
        private final Map<String, Instant> lastGood = new ConcurrentHashMap<>();

        /** 대여 내역 보기: 5분 안에 좋다고 한 사람이면 장부 없이도 보여 줘요. */
        @GetMapping("/work/read") ResponseEntity<String> read() {
            String who = me().getSubject();
            try {
                if (!active(who)) return ResponseEntity.status(401).build();
                lastGood.put(who, Instant.now());
                return ResponseEntity.ok("R1");
            } catch (IllegalStateException down) {
                Instant edge = Instant.now().minus(Duration.ofMinutes(5));
                return lastGood.getOrDefault(who, Instant.EPOCH).isAfter(edge)
                        ? ResponseEntity.ok("R1") : ResponseEntity.status(503).build();
            }
        }
        /** 반납 요청: 적어 두고, 장부가 살아난 뒤에 확인하고 처리해요. */
        @PostMapping("/work/return") ResponseEntity<String> giveBack() {
            try {
                return active(me().getSubject()) ? ResponseEntity.ok("받음")
                        : ResponseEntity.status(401).build();
            } catch (IllegalStateException down) {
                WAITING.add(me().getSubject());
                return ResponseEntity.accepted().body("확인 중");
            }
        }
        /** 관리자 권한 주기: 모르면 안 해요. */
        @PostMapping("/work/grant") ResponseEntity<String> grant() {
            try {
                return active(me().getSubject()) ? ResponseEntity.ok("줌")
                        : ResponseEntity.status(401).build();
            } catch (IllegalStateException down) {
                return ResponseEntity.status(503).header("Retry-After", "30").build();
            }
        }
        // #endregion
        static boolean active(String who) { return BOOK.ask(() -> BOOK.member.getOrDefault(who, false)); }
    }
    static final Queue<String> WAITING = new ConcurrentLinkedQueue<>();

    static String token() { var now = Instant.now(); return SIGN.encode(JwtEncoderParameters.from(JwtClaimsSet.builder().id(UUID.randomUUID().toString()).subject("u1").issuedAt(now).expiresAt(now.plusSeconds(300)).build())).getTokenValue(); }
    static Web.Server s; static int hit(int way, String t) { return s.caller().with(t).get("/" + way).status(); }
    static final int[] W = {30, 11, 11, 11, 11, 11};
    static void line(String when, String t) { var c = new Object[6]; c[0] = when; for (int i = 0; i < 5; i++) c[i + 1] = hit(i, t); row(W, c); }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            s = server; int n = 0; for (String w : WAYS.keySet()) say("%s %s", new String[]{"가", "나", "다", "라", "마"}[n++], w);
            say(""); row(W, "일", "가", "나", "다", "라", "마"); String phone = token(), tablet = token(); line("로그인한 직후", phone);
            BOOK.cut.add(CHECK.decode(phone).getId()); line("전화기 토큰 하나를 끊음", phone); nap(1100); line("같은 때, 태블릿 토큰", tablet);
            BOOK.since.put("u1", Instant.now()); BOOK.member.put("u1", false); String third = tablet; line("퇴사 처리 직후, 태블릿 토큰", third); nap(1100); line("1초 뒤", third);
            BOOK.down = true; nap(1100); line("장부가 멈춤", third); BOOK.down = false;

            BOOK.member.put("u1", true); String back = token(); int[] v = {40, 12, 12}; say(""); row(v, "\"이 시각 뒤 것만\"의 함정", "답"); row(v, "다시 입사해 새로 로그인", hit(2, back));
            nap(1000 - System.currentTimeMillis() % 1000 + 200); BOOK.since.put("u1", Instant.now()); row(v, "모두 끊고 같은 1초 안에 다시 로그인", hit(2, token())); nap(1000); row(v, "모두 끊고 1초 뒤 다시 로그인", hit(2, token()));

            String t = token(); var c = s.caller().with(t); say(""); row(v, "장부가 멈췄을 때의 규칙", "멈추기 전", "멈춘 동안"); int a = c.get("/work/read").status(), b = c.post("/work/return").status(), g = c.post("/work/grant").status(); BOOK.down = true;
            row(v, "대여 내역 보기", a, c.get("/work/read").status()); row(v, "반납 요청", b, c.post("/work/return").status()); row(v, "관리자 권한 주기", g, c.post("/work/grant").status()); BOOK.down = false; row(v, "살아난 뒤 확인할 반납", WAITING.size() + "건");
        }
    }
}
