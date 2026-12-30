package lab;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;

/** 토큰 서버(15-04)가 서명한 토큰을 확인해요. 실습에서 만료가 바로 보이게 시계 오차는 0으로 했어요(기본 60초). */
@Configuration
class Keys {
    @Bean JwtDecoder decoder() {
        NimbusJwtDecoder d = NimbusJwtDecoder.withJwkSetUri("http://issuer:9000/jwks.json").build();
        d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(Duration.ZERO), new JwtIssuerValidator("https://auth.example.com"),
            new JwtClaimValidator<java.util.List<String>>("aud", a -> a != null && a.contains("https://api.example.com"))));
        return d;
    }
}
