package ride;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** 오류 화면으로 가는 길만 열어요. 없으면 400이나 500이 보안 규칙에 막혀 401이나 403으로 보여요. */
@Configuration(proxyBeanMethods = false)
public class ErrorDoor {
    @Bean @Order(0) public SecurityFilterChain errors(HttpSecurity http) throws Exception {
        return http.securityMatcher(q -> q.getDispatcherType() == DispatcherType.ERROR).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }
}
