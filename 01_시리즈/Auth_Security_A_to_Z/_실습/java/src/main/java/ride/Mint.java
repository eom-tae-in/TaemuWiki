package ride;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/** 시험용 토큰을 찍어요. 한 칸씩 바꿔 가며 어떤 토큰이 거절되는지 볼 때 써요. */
public final class Mint {
    private Mint() { }
    /** 바꿀 수 있는 칸. 처음 값은 모두 받아들여지는 값이에요. */
    public static final class Spec {
        public String issuer = Ride.ISSUER, sub = "u1", type = "at+jwt", client = Ride.CLIENT, scope = Ride.READ;
        public List<String> audience = List.of(Ride.API);
        public long from = -30, until = 600;              // 지금부터 몇 초
        public Consumer<JwtClaimsSet.Builder> more = c -> { };
    }
    public static String token(JwtEncoder key, Consumer<Spec> change) {
        var s = new Spec(); change.accept(s); var now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(s.issuer).subject(s.sub).audience(s.audience).id(UUID.randomUUID().toString())
                .issuedAt(now.minusSeconds(Math.max(1800, -s.until + 60))).notBefore(now.plusSeconds(s.from)).expiresAt(now.plusSeconds(s.until))
                .claim("client_id", s.client).claim("scope", s.scope);
        s.more.accept(claims);
        return key.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).type(s.type).build(), claims.build())).getTokenValue();
    }
    public static String access(JwtEncoder key, String who, String... scopes) { return token(key, s -> { s.sub = who; s.scope = String.join(" ", scopes); }); }
    public static String bearer(JwtEncoder key, String who, String... scopes) { return "Bearer " + access(key, who, scopes); }
}
