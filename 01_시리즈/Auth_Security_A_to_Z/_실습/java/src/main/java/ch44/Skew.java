package ch44;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.time.*;
import java.util.*;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import ride.*;

/** 수명이 긴 토큰과, 발급하는 쪽과 확인하는 쪽의 시계가 다를 때를 봐요. */
public class Skew {
    static final RSAKey KEY = Keys.newKey(); static final JwtEncoder SIGN = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(KEY)));
    static final Instant T0 = Instant.parse("2026-12-01T00:00:00Z");

    /** 발급하는 쪽의 시계가 at일 때 찍은 토큰. */
    static String issue(Instant at, Duration life) {
        return SIGN.encode(JwtEncoderParameters.from(JwsHeader.with(org.springframework.security.oauth2.jose.jws.SignatureAlgorithm.RS256).build(), JwtClaimsSet.builder().subject("u1").issuedAt(at).notBefore(at).expiresAt(at.plus(life)).build())).getTokenValue();
    }
    // #region check
    /** 확인하는 쪽의 시계가 now일 때 받아 주는지. 봐주는 시간은 처음 값 60초예요. */
    static boolean ok(String token, Instant now) throws Exception {
        var time = new JwtTimestampValidator();
        time.setClock(Clock.fixed(now, ZoneOffset.UTC));
        var decoder = NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).build();
        decoder.setJwtValidator(time);
        try { decoder.decode(token); return true; }
        catch (JwtValidationException e) { return false; }
    }
    // #endregion
    static String word(boolean b) { return b ? "받음" : "거절"; }

    @Boot @Import({Issuer.class, PortalDoor.class, Keys.class}) static class Auth {
        @Bean @Primary RegisteredClientRepository apps() { return new InMemoryRegisteredClientRepository(app("same", ONE, true), app("rotate", TWO, false)); }
    }
    static final String ONE = random(), TWO = random();
    static RegisteredClient app(String id, String secret, boolean reuse) {
        return RegisteredClient.withId(id).clientId(id).clientSecret("{noop}" + secret).clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE).authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri(CALLBACK).scope("openid").scope(READ).clientSettings(ClientSettings.builder().requireProofKey(true).build()).tokenSettings(TokenSettings.builder().reuseRefreshTokens(reuse).refreshTokenTimeToLive(Duration.ofSeconds(2)).build()).build();
    }
    /** 갱신 토큰의 수명은 2초. 1초마다 네 번 갱신해요. */
    static Object[] keep(Web.Server auth, String id, String secret) {
        var b = auth.caller(); PortalDoor.login(b, "u1"); var t = new Trip(id, CALLBACK, "openid " + READ); var f = t.swap(t.go(b).query("code")); f.remove("client_id");
        String refresh = field(auth.caller().post("/oauth2/token", f, "Authorization", basic(id, secret)).body(), "refresh_token"); var out = new ArrayList<Object>(); out.add(id.equals("same") ? "같은 것을 계속 씀(처음 값)" : "쓸 때마다 새것");
        for (int i = 1; i <= 4; i++) { nap(1000); var r = auth.caller().post("/oauth2/token", Map.of("grant_type", "refresh_token", "refresh_token", refresh), "Authorization", basic(id, secret)); out.add(r.status()); if (r.status() == 200) refresh = field(r.body(), "refresh_token"); }
        return out.toArray();
    }

    public static void main(String[] args) throws Exception {
        String five = issue(T0, Duration.ofMinutes(5)), month = issue(T0, Duration.ofDays(30)); int[] w = {30, 14, 14, 24};
        row(w, "로그인하고 1시간 뒤 퇴사", "5분 토큰", "30일 토큰", "30일 토큰 + 소속 확인");
        Object[][] when = {{"로그인 1분 뒤", Duration.ofMinutes(1)}, {"퇴사 1분 뒤", Duration.ofMinutes(61)}, {"퇴사 다음 날", Duration.ofDays(1)}, {"로그인 29일 뒤", Duration.ofDays(29)}};
        for (Object[] x : when) { Duration d = (Duration) x[1]; boolean left = d.compareTo(Duration.ofHours(1)) > 0; row(w, x[0], word(ok(five, T0.plus(d))), word(ok(month, T0.plus(d))), word(ok(month, T0.plus(d)) && !left)); }

        say(""); int[] v = {36, 18, 22}; row(v, "발급하는 서버의 시계(수명 5분)", "방금 받은 토큰", "진짜로 쓸 수 있는 시간");
        for (int s : new int[]{0, 30, 120, -120, -400}) {
            String t = issue(T0.plusSeconds(s), Duration.ofMinutes(5)); int sec = 0; for (int i = 0; i < 1000; i++) if (ok(t, T0.plusSeconds(i))) sec++;
            row(v, s == 0 ? "맞음" : Math.abs(s) + "초 " + (s > 0 ? "빠름" : "느림"), word(ok(t, T0)), sec + "초");
        }
        try (var auth = Web.start(Auth.class, "spring.main.allow-bean-definition-overriding=true")) {
            say(""); int[] z = {34, 8, 8, 8, 8}; row(z, "갱신 토큰의 수명이 2초일 때", "1초", "2초", "3초", "4초");
            var a = java.util.concurrent.CompletableFuture.supplyAsync(() -> keep(auth, "same", ONE)); Object[] two = keep(auth, "rotate", TWO); row(z, a.get()); row(z, two);
        }
    }
}
