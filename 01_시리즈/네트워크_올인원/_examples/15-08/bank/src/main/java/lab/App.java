package lab;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.authorization.AuthorizationManagerFactories;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.webauthn.management.MapPublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.MapUserCredentialRepository;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 비밀번호로도, 패스키로도 들어와요. 이체는 5분 안에 패스키를 쓴 사람만 할 수 있어요. */
@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
        var passkeyNow = AuthorizationManagerFactories.multiFactor()
            .requireFactor(f -> f.webauthnAuthority().validDuration(Duration.ofMinutes(5))).build();
        return http.authorizeHttpRequests(a -> a
                .requestMatchers("/transfer").access(passkeyNow.authenticated())
                .anyRequest().authenticated())
            .formLogin(Customizer.withDefaults())
            .webAuthn(w -> w.rpId("example.com").allowedOrigins("https://www.example.com"))
            .build();
    }

    @Bean PublicKeyCredentialUserEntityRepository people() { return new MapPublicKeyCredentialUserEntityRepository(); }
    @Bean UserCredentialRepository keys() { return new MapUserCredentialRepository(); }

    @GetMapping("/me") Map<String, Object> me(Authentication who) {
        return Map.of("name", who.getName(), "by", who.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList());
    }
    @GetMapping("/transfer") String transfer() { return "이체 화면"; }
}

/** 서버가 패스키에 대해 가진 것 전부. 배우려고 보여 주는 것이에요. */
@RestController
class Stored {
    final PublicKeyCredentialUserEntityRepository people; final UserCredentialRepository keys;
    Stored(PublicKeyCredentialUserEntityRepository people, UserCredentialRepository keys) { this.people = people; this.keys = keys; }

    @GetMapping("/stored") List<Map<String, Object>> stored(Authentication who) {
        return keys.findByUserId(people.findByUsername(who.getName()).getId()).stream().map(k -> Map.<String, Object>of(
            "id", k.getCredentialId().toBase64UrlString(), "publicKey", Base64.getEncoder().encodeToString(k.getPublicKey().getBytes()),
            "label", k.getLabel())).toList();
    }
}
