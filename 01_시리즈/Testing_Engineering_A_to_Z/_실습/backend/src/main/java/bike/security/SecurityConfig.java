package bike.security;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.*;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.util.function.Supplier;

@Configuration
public class SecurityConfig {
    // #region chain
    @Bean SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
                .addFilterBefore(new TokenFilter(), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(r -> r
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()  // 오류 화면은 통과
                        .requestMatchers("/tenants/{tenant}/**").access(SecurityConfig::sameTenant)
                        .anyRequest().denyAll())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(c -> c.disable())                  // 쿠키가 아니라 헤더의 토큰으로 알아보니 꺼요
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((q, a, x) -> JsonError.write(a, 401, "LOGIN_REQUIRED"))
                        .accessDeniedHandler((q, a, x) -> JsonError.write(a, 403, "WRONG_TENANT")))
                .build();
    }

    /** 주소의 지역과 사용자의 지역이 같을 때만 들어와요. */
    private static AuthorizationDecision sameTenant(Supplier<? extends Authentication> who,
                                                    RequestAuthorizationContext request) {
        String needed = "TENANT_" + request.getVariables().get("tenant");
        return new AuthorizationDecision(who.get().getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(needed)));
    }
    // #endregion
}
