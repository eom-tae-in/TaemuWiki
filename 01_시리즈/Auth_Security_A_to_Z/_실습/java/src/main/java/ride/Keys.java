package ride;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

/** 서명 키와 검증기. 키는 켤 때마다 새로 만들어요. */
@Configuration(proxyBeanMethods = false)
public class Keys {
    public static RSAKey newKey() {
        try { return new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate(); }
        catch (com.nimbusds.jose.JOSEException e) { throw new IllegalStateException(e); }
    }
    @Bean public RSAKey signingKey() { return newKey(); }
    @Bean public JWKSource<SecurityContext> jwks(RSAKey key) { return new ImmutableJWKSet<>(new JWKSet(key)); }
    @Bean public JwtEncoder encoder(JWKSource<SecurityContext> source) { return new NimbusJwtEncoder(source); }

    /** 인가 서버가 내주는 액세스 토큰에 종류, 대상, 클라이언트를 적어요. */
    // #region claims
    @Bean public OAuth2TokenCustomizer<JwtEncodingContext> claims() {
        return ctx -> {
            if (!OAuth2TokenType.ACCESS_TOKEN.equals(ctx.getTokenType())) return;
            ctx.getJwsHeader().type("at+jwt");
            ctx.getClaims().audience(List.of(Ride.API))
                    .claim("client_id", ctx.getRegisteredClient().getClientId());
        };
    }
    // #endregion

    // #region decoder
    @Bean public JwtDecoder accessDecoder(RSAKey key) throws Exception {
        var decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .validateType(false).build();                  // 종류는 아래 검증기가 봐요
        decoder.setJwtValidator(JwtValidators.createAtJwtValidator()
                .issuer(Ride.ISSUER).audience(Ride.API).clientId(Ride.CLIENT).build());
        return decoder;
    }
    // #endregion
}
