package ch49;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.*;
import java.util.*;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import ride.*;

/** 토큰을 기기의 키에 묶어요(DPoP). 토큰만 훔쳐서는 못 쓰는지 봐요. */
public class BoundKey {
    @Import(Ride.class) @Configuration static class Lab {
        // #region door
        @Bean @Order(2) SecurityFilterChain api(HttpSecurity http) throws Exception {
            return http.securityMatcher("/api/**").csrf(c -> c.disable())
                    .sessionManagement(m -> m
                            .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2ResourceServer(r -> r
                            .jwt(Customizer.withDefaults())
                            .dPoP(Customizer.withDefaults()))    // 이 줄이 있어야 켜져요
                    .build();
        }
        // #endregion
    }
    // #region proof
    /** 요청마다 새로 서명해요. 어느 주소에, 어떻게, 언제, 어떤 토큰인지 적어요. */
    static String proof(ECKey key, String method, String url, String token)
            throws Exception {
        var claims = new JWTClaimsSet.Builder()
                .jwtID(UUID.randomUUID().toString()).issueTime(new Date())
                .claim("htm", method).claim("htu", url);
        if (token != null) claims.claim("ath", s256(token));         // 토큰의 해시
        var head = new JWSHeader.Builder(JWSAlgorithm.ES256)
                .type(new JOSEObjectType("dpop+jwt"))
                .jwk(key.toPublicJWK()).build();
        var jwt = new SignedJWT(head, claims.build());
        jwt.sign(new ECDSASigner(key));                              // 기기 안의 키로
        return jwt.serialize();
    }
    // #endregion
    public static void main(String[] args) throws Exception {
        int[] w = {48, 8};
        try (var s = Web.start(Lab.class, "spring.main.allow-bean-definition-overriding=true")) {
            ECKey phone = new ECKeyGenerator(Curve.P_256).generate(), thief = new ECKeyGenerator(Curve.P_256).generate(); String api = s.url("/api/tenants/A/rentals/R1");
            var person = s.caller(); PortalDoor.login(person, "u1"); var trip = new Trip();
            var got = s.caller().post("/oauth2/token", trip.swap(trip.go(person).query("code")), "DPoP", proof(phone, "POST", s.url("/oauth2/token"), null)).body(); String token = field(got, "access_token");
            row(new int[]{20}, "token_type", field(got, "token_type")); row(new int[]{20}, "토큰의 cnf.jkt", payload(token).contains(phone.computeThumbprint().toString()) ? "전화기 키의 지문" : "없음"); say("");
            row(w, "대여 API를 부르는 쪽", "답");
            String mine = proof(phone, "GET", api, token);
            row(w, "전화기: 토큰 + 새 증명", s.caller().get(api, "Authorization", "DPoP " + token, "DPoP", mine).status());
            row(w, "도둑: 토큰만 Bearer로", s.caller().get(api, "Authorization", "Bearer " + token).status());
            row(w, "도둑: 토큰 + 자기 키로 만든 증명", s.caller().get(api, "Authorization", "DPoP " + token, "DPoP", proof(thief, "GET", api, token)).status());
            row(w, "도둑: 토큰 + 엿본 증명을 그대로", s.caller().get(api, "Authorization", "DPoP " + token, "DPoP", mine).status());
            row(w, "도둑: 토큰 + 다른 주소용 증명", s.caller().get(api, "Authorization", "DPoP " + token, "DPoP", proof(phone, "GET", s.url("/api/tenants/A/rentals/R2"), token)).status());
        }
    }
}
