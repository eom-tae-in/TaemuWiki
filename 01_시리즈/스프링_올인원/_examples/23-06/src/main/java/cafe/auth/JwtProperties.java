package cafe.auth;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("cafe.jwt")
public record JwtProperties(@NotNull @Size(min = 32) @Pattern(regexp = "(?!\\$\\{).*", message = "환경 변수가 비어 있어요") String secret,
                            @DefaultValue("10m") Duration ttl) {

    @Override
    public String toString() {
        return "JwtProperties[ttl=" + ttl + "]";                          // 비밀은 로그에도 안 남겨요
    }
}
