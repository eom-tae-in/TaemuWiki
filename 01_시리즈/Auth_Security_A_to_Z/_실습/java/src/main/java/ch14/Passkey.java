package ch14;

import java.util.UUID;
import kit.Boot;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 패스키로 로그인하는 서버. browser/14-passkey가 진짜 브라우저와 가상 인증기로 불러요. */
@Boot @RestController
public class Passkey {
    // #region chain
    @Bean SecurityFilterChain door(HttpSecurity http, Environment env)
            throws Exception {
        return http
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .formLogin(Customizer.withDefaults())
                .webAuthn(w -> w
                        .rpName("공공자전거")
                        .rpId("rent.example.test")            // 패스키가 묶일 이름
                        .allowedOrigins(env.getProperty("lab.origin")))
                .build();
    }
    // #endregion
    @Bean UserDetailsService people(Environment env) { return new InMemoryUserDetailsManager(User.withUsername("u1").password("{noop}" + env.getProperty("lab.password", UUID.randomUUID().toString())).roles("USER").build()); }
    @GetMapping("/me") String me(Authentication who) { return who.getName() + " " + who.getAuthorities().stream().map(Object::toString).filter(s -> s.contains("FACTOR") || s.contains("factor")).map(s -> s.replaceAll(".*(FACTOR_[A-Z_]+).*", "$1")).sorted().toList(); }
}
