package cafe.auth;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/** 로그인 창구. 세션 쿠키로 기억하고, CSRF를 막아요. */
@Configuration
public class WebSecurityConfig {
    @Bean
    SecurityFilterChain web(HttpSecurity http, ObjectProvider<ClientRegistrationRepository> social, KakaoLogin kakao) {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/", "/index.html", "/error", "/oauth2/jwks", "/v3/api-docs/**", "/swagger-ui/**").permitAll()
                        .anyRequest().authenticated())
                .formLogin(f -> f.defaultSuccessUrl("/", true))
                .logout(l -> l.logoutSuccessUrl("/"))
                .csrf(c -> c.spa())
                .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        PathPatternRequestMatcher.pathPattern("/auth/**")));                 // 화면이 아니라 코드가 부르는 주소
        if (social.getIfAvailable() != null) {                            // kakao 프로파일을 켰을 때만
            http.oauth2Login(o -> o.defaultSuccessUrl("/", true).userInfoEndpoint(u -> u.userService(kakao)));
        }
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
