import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.jwk.source.*;
import com.nimbusds.jose.proc.*;
import com.nimbusds.jwt.*;
import com.nimbusds.jwt.proc.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/** 널리 쓰는 라이브러리(Nimbus JOSE + JWT)로 JWT를 검증하고, 거절해야 할 것을 정말 거절하는지 봐요. */
public class Token {
    static final String ISSUER = "https://login.pebble.test", AUDIENCE = "rental-api";

    // region verifier
    static ConfigurableJWTProcessor<SecurityContext> verifier(JWKSet trustedKeys) {
        var processor = new DefaultJWTProcessor<SecurityContext>();
        processor.setJWSTypeVerifier(new DefaultJOSEObjectTypeVerifier<>(new JOSEObjectType("at+jwt")));
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
            JWSAlgorithm.ES256, new ImmutableJWKSet<>(trustedKeys)));          // 방식은 서버가 정해요
        processor.setJWTClaimsSetVerifier(new DefaultJWTClaimsVerifier<>(
            AUDIENCE, new JWTClaimsSet.Builder().issuer(ISSUER).build(),       // 받는 이와 발급자
            Set.of("sub", "exp", "region")));                                  // 꼭 있어야 하는 것
        return processor;
    }
    // endregion

    static JWTClaimsSet.Builder claims() {
        Instant now = Instant.now();
        return new JWTClaimsSet.Builder().issuer(ISSUER).audience(AUDIENCE).subject("U1").claim("region", "A")
            .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300)));
    }

    static String sign(ECKey key, String type, JWTClaimsSet c) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256)
            .type(new JOSEObjectType(type)).keyID(key.getKeyID()).build(), c);
        jwt.sign(new ECDSASigner(key));
        return jwt.serialize();
    }

    static String b64(String s) { return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    static String text(String s) { return new String(Base64.getUrlDecoder().decode(s), StandardCharsets.UTF_8); }

    static void check(String name, String token, JWKSet trusted) {
        String result;
        try { JWTClaimsSet c = verifier(trusted).process(token, null); result = "통과. sub=" + c.getSubject() + ", region=" + c.getClaim("region"); }
        catch (Exception e) { result = "거절. " + e.getMessage(); }
        System.out.println(name + "\n    → " + result);
    }

    public static void main(String[] args) throws Exception {
        ECKey k1 = new ECKeyGenerator(Curve.P_256).keyID("2026-11").generate();
        ECKey k2 = new ECKeyGenerator(Curve.P_256).keyID("2026-12").generate();
        ECKey stranger = new ECKeyGenerator(Curve.P_256).keyID("2026-12").generate();
        JWKSet both = new JWKSet(List.of(k1.toPublicJWK(), k2.toPublicJWK())), onlyNew = new JWKSet(k2.toPublicJWK());

        String good = sign(k2, "at+jwt", claims().build());
        String[] p = good.split("\\.");
        System.out.println("머리말: " + text(p[0]));
        System.out.println("내용  : " + text(p[1]).replaceAll("\\d{10}", "…"));
        System.out.println("열쇠가 없어도 내용은 읽혀요. 서명 " + Base64.getUrlDecoder().decode(p[2]).length + "바이트가 막는 것은 고치기예요\n");

        check("1. 정상", good, both);
        check("2. region을 B로 고침", p[0] + "." + b64(text(p[1]).replace("\"region\":\"A\"", "\"region\":\"B\"")) + "." + p[2], both);
        check("3. 서명을 없애고 alg를 none으로", b64("{\"alg\":\"none\",\"typ\":\"at+jwt\"}") + "." + p[1] + ".", both);
        check("4. 모르는 사람이 같은 kid로 서명", sign(stranger, "at+jwt", claims().build()), both);
        check("5. 만료됨 (10분 전)", sign(k2, "at+jwt", claims().expirationTime(Date.from(Instant.now().minusSeconds(600))).build()), both);
        check("6. 다른 API에 쓰라고 준 것", sign(k2, "at+jwt", claims().audience("stats-api").build()), both);
        check("7. 다른 발급자", sign(k2, "at+jwt", claims().issuer("https://other.test").build()), both);
        check("8. 로그인 확인용(ID 토큰)을 API에 보냄", sign(k2, "JWT", claims().build()), both);
        check("9. 옛 열쇠로 서명, 교체 중", sign(k1, "at+jwt", claims().build()), both);
        check("10. 옛 열쇠로 서명, 옛 열쇠를 뺀 뒤", sign(k1, "at+jwt", claims().build()), onlyNew);
    }
}
