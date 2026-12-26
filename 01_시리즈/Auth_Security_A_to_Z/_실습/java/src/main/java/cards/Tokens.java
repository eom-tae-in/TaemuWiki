package cards;

import static kit.Kit.*;
import static ride.Ride.*;

import java.time.*;
import java.util.List;
import java.util.function.Consumer;
import kit.Web;
import org.springframework.security.oauth2.jwt.*;
import ride.Keys;
import ride.Mint;
import ride.Ride;

/** F01~F05: 토큰을 한 칸씩 바꿔 넣어 봐요. 토큰 원문은 찍지 않아요. */
public class Tokens {
    static final int[] W = {38, 6, 24};
    static Web.Server s; static JwtEncoder key;
    static void ask(String what, String token) { show(what, s.caller().with(token).get("/api/tenants/A/rentals/R1")); }
    static void show(String what, Web.Reply r) { String h = r.header("WWW-Authenticate"); String e = Web.query("?" + h.replace("\"", "").replace(", ", "&").replace("Bearer ", ""), "error"); row(W, what, r.status(), e == null ? h.isEmpty() ? "-" : "오류 코드 없음" : e, h.contains("eyJ") ? "토큰이 샘!" : ""); }
    static String change(Consumer<Mint.Spec> c) { return Mint.token(key, c); }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("F05")) { clock(); return; }
        try (var server = Web.start(Ride.class)) {
            s = server; key = s.get(JwtEncoder.class); row(W, "보낸 토큰", "답", "WWW-Authenticate의 오류", "");
            switch (args[0]) {
                case "F01" -> { show("없음", s.caller().get("/api/tenants/A/rentals/R1")); var other = new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableJWKSet<>(new com.nimbusds.jose.jwk.JWKSet(Keys.newKey()))); ask("칸은 모두 맞고 다른 키로 서명", Mint.token(other, c -> { })); ask("맞는 키로 서명", change(c -> { })); }
                case "F02" -> { ask("그대로", change(c -> { })); ask("발급자만 다름", change(c -> c.issuer = "https://other.example.test")); ask("대상만 다름", change(c -> c.audience = List.of("https://billing.example.test"))); ask("종류만 다름(JWT)", change(c -> c.type = "JWT")); ask("클라이언트만 다름", change(c -> c.client = "someone-else")); }
                case "F03" -> { ask("지금 되는 토큰", change(c -> { })); ask("10분 전에 끝남", change(c -> { c.from = -900; c.until = -600; })); ask("10분 뒤부터", change(c -> { c.from = 600; c.until = 1200; })); ask("30초 전에 끝남", change(c -> { c.from = -900; c.until = -30; })); ride.Store.member(s.get(org.springframework.jdbc.core.JdbcTemplate.class), "u1", "A", false); ask("시간은 맞고 소속이 끝난 u1", change(c -> { })); }
                case "F04" -> { String p = "/api/tenants/A/rentals/R1/return-requests"; show("없음", s.caller().post(p)); show("끝난 토큰", s.caller().with(change(c -> { c.from = -900; c.until = -600; })).post(p)); show("조회 범위뿐인 토큰", s.caller().with(Mint.access(key, "u1", READ)).post(p)); show("반납 범위가 있는 토큰", s.caller().with(Mint.access(key, "u1", RETURN)).post(p)); }
                default -> throw new IllegalArgumentException(args[0]);
            }
        }
    }

    // #region clock
    /** 시계를 우리가 정해서, 기한의 바로 앞과 정각과 바로 뒤를 물어봐요. */
    static boolean alive(Instant until, Instant now, Duration skew) {
        var check = new JwtTimestampValidator(skew);
        check.setClock(Clock.fixed(now, ZoneOffset.UTC));
        var token = Jwt.withTokenValue("시험").header("alg", "none")
                .issuedAt(until.minusSeconds(300)).expiresAt(until).build();
        return !check.validate(token).hasErrors();
    }
    // #endregion
    static void clock() {
        var until = Instant.parse("2026-12-25T00:05:00Z"); int[] w = {26, 14, 14, 14}; row(w, "검증기의 시계", "차이 0초", "차이 30초", "차이 60초(처음 값)");
        for (int d : new int[]{-1, 0, 1, 30, 31, 60, 61}) { Object[] r = new Object[4]; r[0] = d == 0 ? "기한 정각" : "기한 " + Math.abs(d) + "초 " + (d < 0 ? "전" : "뒤"); int i = 1; for (int skew : new int[]{0, 30, 60}) r[i++] = alive(until, until.plusSeconds(d), Duration.ofSeconds(skew)) ? "받음" : "거절"; row(w, r); }
    }
}
