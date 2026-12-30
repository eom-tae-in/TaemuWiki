package lab;

import java.util.List;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

/** 인가 서버. 할 일은 거의 모두 application.yaml에 있어요. */
@SpringBootApplication
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    /** 접근 토큰의 aud를 받을 API로 적어요. 기본값은 토큰을 받아 간 앱의 이름이에요. */
    @Bean OAuth2TokenCustomizer<JwtEncodingContext> forApi() {
        return c -> {
            if (OAuth2TokenType.ACCESS_TOKEN.equals(c.getTokenType())) c.getClaims().audience(List.of("https://api.example.com"));
        };
    }
}
