package ride;

import java.util.Map;
import java.util.UUID;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 브라우저로 로그인하는 문. 세션 쿠키를 써요. */
@Configuration(proxyBeanMethods = false)
public class PortalDoor {
    /** 실험용 비밀번호. 켤 때마다 새로 만들고 어디에도 찍지 않아요. */
    public static final String PASSWORD = UUID.randomUUID().toString();

    @Bean public PasswordEncoder passwords() { return PasswordEncoderFactories.createDelegatingPasswordEncoder(); }
    @Bean public UserDetailsService people(PasswordEncoder passwords) {
        var people = new InMemoryUserDetailsManager(); String kept = passwords.encode(PASSWORD);
        for (String who : new String[]{"u1", "u2", "m1", "u3"}) people.createUser(User.withUsername(who).password(kept).roles("USER").build());
        return people;
    }

    // #region chain
    @Bean @Order(3)
    public SecurityFilterChain portal(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/portal/csrf").permitAll()
                        .requestMatchers("/portal", "/portal/notice").authenticated()
                        .anyRequest().denyAll())
                .formLogin(f -> f.defaultSuccessUrl("/portal").permitAll())
                .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll())
                .build();
    }
    // #endregion

    @RestController
    static class Pages {
        @GetMapping("/portal/csrf") String csrf(CsrfToken token) { return token.getToken(); }
        @GetMapping("/portal") String portal() { return "signed-in"; }
        @PostMapping("/portal/notice") String notice() { return "accepted"; }
    }

    /** 브라우저처럼 로그인해요. 쿠키는 부르는 쪽의 통에 남아요. */
    public static Web.Reply login(Web.Caller who, String name) {
        return who.post("/login", Map.of("username", name, "password", PASSWORD, "_csrf", csrf(who)));
    }
    public static String csrf(Web.Caller who) { return who.get("/portal/csrf").body(); }
}
