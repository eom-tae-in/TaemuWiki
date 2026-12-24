package cafe.auth;

import jakarta.validation.constraints.NotNull;
import java.security.interfaces.RSAPrivateKey;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("cafe.jwt")
public record JwtProperties(@NotNull RSAPrivateKey privateKey, @DefaultValue("10m") Duration ttl) {
    @Override
    public String toString() {
        return "JwtProperties[ttl=" + ttl + "]";                          // 비밀은 로그에도 안 남겨요
    }
}
