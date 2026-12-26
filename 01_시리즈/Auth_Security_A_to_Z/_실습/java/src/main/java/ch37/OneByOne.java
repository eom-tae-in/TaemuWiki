package ch37;

import static kit.Kit.*;

import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.util.*;
import java.util.function.Consumer;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import ride.*;

/** 같은 인가 서버가 서명한 토큰을, 얼마나 물어보는지가 다른 세 확인에 넣어 봐요. */
public class OneByOne {
    static final RSAKey KEY = Keys.newKey();

    // #region checks
    /** 서명, 기한, 발급자만. 설정에 issuer-uri만 적은 것과 같은 범위예요. */
    static OAuth2TokenValidator<Jwt> issuerOnly() {
        return new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(), new JwtIssuerValidator(Ride.ISSUER));
    }
    /** 거기에 "우리 API에 낼 것인가"를 더해요. */
    static OAuth2TokenValidator<Jwt> withAudience() {
        return new DelegatingOAuth2TokenValidator<>(issuerOnly(),
                new JwtClaimValidator<List<String>>("aud",
                        aud -> aud != null && aud.contains(Ride.API)));
    }
    /** 이 책의 확인. 종류와 클라이언트까지 봐요(RFC 9068). */
    static OAuth2TokenValidator<Jwt> all() {
        return JwtValidators.createAtJwtValidator()
                .issuer(Ride.ISSUER).audience(Ride.API)
                .clientId(Ride.CLIENT).build();
    }
    // #endregion
    static JwtDecoder door(OAuth2TokenValidator<Jwt> v) throws Exception { var d = NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).validateType(false).build(); d.setJwtValidator(v); return d; }
    static String ask(JwtDecoder d, String token) { try { d.decode(token); return "받음"; } catch (JwtException e) { return "거절"; } }

    public static void main(String[] args) throws Exception {
        var key = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(KEY))); var doors = List.of(door(issuerOnly()), door(withAudience()), door(all())); int[] w = {36, 14, 16, 16};
        var tokens = new LinkedHashMap<String, Consumer<Mint.Spec>>();
        tokens.put("대여 API용 액세스 토큰", s -> { });
        tokens.put("청구 API용 액세스 토큰", s -> s.audience = List.of("https://billing.example.test"));
        tokens.put("u1의 ID 토큰", s -> { s.audience = List.of(Ride.CLIENT); s.type = "JWT"; });
        tokens.put("대상을 둘 다 적은 ID 토큰", s -> { s.audience = List.of(Ride.CLIENT, Ride.API); s.type = "JWT"; });
        tokens.put("다른 앱이 받은 토큰", s -> s.client = "report-tool");
        tokens.put("다른 발급자", s -> s.issuer = "https://other.example.test");
        tokens.put("10분 전에 끝난 토큰", s -> { s.from = -900; s.until = -600; });
        tokens.put("10분 뒤부터인 토큰", s -> { s.from = 600; s.until = 1200; });
        row(w, "모두 우리 인가 서버가 서명했어요", "발급자까지", "대상까지", "이 책의 확인");
        for (var t : tokens.entrySet()) { String token = Mint.token(key, t.getValue()); row(w, t.getKey(), ask(doors.get(0), token), ask(doors.get(1), token), ask(doors.get(2), token)); }

        var spring = JwtValidators.createDefaultWithIssuer(Ride.ISSUER); int[] v = {36, 14}; say(""); row(v, "스프링의 처음 확인(발급자만 적음)", "답");
        row(v, "종류가 JWT", ask(door(spring), Mint.token(key, s -> s.type = "JWT"))); row(v, "종류가 at+jwt(RFC 9068)", ask(door(spring), Mint.token(key, s -> { }))); row(v, "종류 JWT, 청구 API용", ask(door(spring), Mint.token(key, s -> { s.type = "JWT"; s.audience = List.of("https://billing.example.test"); })));
    }
}
