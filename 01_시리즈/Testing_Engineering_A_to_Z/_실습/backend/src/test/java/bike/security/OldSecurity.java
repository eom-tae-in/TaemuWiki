package bike.security;

import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/** 고치기 전의 설정. 지금 설정에서 DispatcherType.ERROR 한 줄만 없어요. */
@TestConfiguration
public class OldSecurity {
    /** 지금 설정의 규칙을 빼고 아래의 옛 규칙으로 바꿔 끼워요. */
    @Bean static BeanDefinitionRegistryPostProcessor withoutNew() { return registry -> registry.removeBeanDefinition("api"); }

    @Bean SecurityFilterChain oldApi(HttpSecurity http) throws Exception {
        return http
                .addFilterBefore(new TokenFilter(), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(r -> r
                        .requestMatchers("/tenants/{tenant}/**").access((who, request) -> new AuthorizationDecision(
                                who.get().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("TENANT_" + request.getVariables().get("tenant")))))
                        .anyRequest().denyAll())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(c -> c.disable())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((q, a, x) -> JsonError.write(a, 401, "LOGIN_REQUIRED"))
                        .accessDeniedHandler((q, a, x) -> JsonError.write(a, 403, "WRONG_TENANT")))
                .build();
    }
}
