package ch17;

import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import kit.Boot;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.bind.annotation.*;

/** 같은 일(알림 메일 바꾸기)을 여러 문으로 열어 둔 서버. browser/17-csrf가 남의 사이트에서 불러요. */
@Boot @RestController @org.springframework.context.annotation.Import(ride.Keys.class)
public class Csrf {
    @org.springframework.beans.factory.annotation.Autowired JwtEncoder key;
    static final Map<String, String> MAIL = new ConcurrentHashMap<>();
    @Bean UserDetailsService people(org.springframework.core.env.Environment env) { return new InMemoryUserDetailsManager(User.withUsername("u1").password("{noop}" + env.getProperty("lab.password", UUID.randomUUID().toString())).build()); }

    // #region off
    /** CSRF 확인을 끈 문. 세션 쿠키로 로그인을 알아봐요. */
    @Bean @Order(1) SecurityFilterChain open(HttpSecurity http) throws Exception {
        return http.securityMatcher("/open/**")
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .csrf(c -> c.disable()).build();
    }
    // #endregion
    // #region cookie
    /** "JWT를 쓰니 괜찮다"며 끈 문. 토큰을 쿠키에서 꺼내요. */
    @Bean @Order(2) SecurityFilterChain jwtCookie(HttpSecurity http)
            throws Exception {
        return http.securityMatcher("/jwt/**")
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())
                        .bearerTokenResolver(Csrf::fromCookie))
                .sessionManagement(s -> s.sessionCreationPolicy(STATELESS))
                .csrf(c -> c.disable()).build();
    }
    // #endregion
    static String fromCookie(jakarta.servlet.http.HttpServletRequest q) { if (q.getCookies() != null) for (var c : q.getCookies()) if (c.getName().equals("at")) return c.getValue(); return null; }
    // #region bearer
    /** 토큰을 머리글로만 받는 문. 그런데 세션을 어떻게 할지 안 적었어요. */
    @Bean @Order(3) SecurityFilterChain bearer(HttpSecurity http)
            throws Exception {
        return http.securityMatcher("/bearer/**")
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
                .csrf(c -> c.disable()).build();
    }
    // #endregion
    @Bean @Order(3) SecurityFilterChain stateless(HttpSecurity http) throws Exception { return http.securityMatcher("/stateless/**").authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).sessionManagement(s -> s.sessionCreationPolicy(STATELESS)).csrf(c -> c.disable()).build(); }
    // #region fetch
    /** 토큰 대신 브라우저가 붙이는 Sec-Fetch-Site를 보는 문. */
    @Bean @Order(4) SecurityFilterChain fetchSite(HttpSecurity http)
            throws Exception {
        RequestMatcher foreign = q -> !q.getMethod().equals("GET")
                && !"same-origin".equals(q.getHeader("Sec-Fetch-Site"));
        return http.securityMatcher("/fetch/**").csrf(c -> c.disable())
                .authorizeHttpRequests(a -> a
                        .requestMatchers(foreign).denyAll()
                        .anyRequest().authenticated()).build();
    }
    // #endregion
    @Bean @Order(5) SecurityFilterChain rest(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.requestMatchers("/csrf", "/start", "/mail", "/seed").permitAll().anyRequest().authenticated()).formLogin(Customizer.withDefaults()).build(); }

    @PostMapping({"/open/mail", "/jwt/mail", "/bearer/mail", "/stateless/mail", "/fetch/mail", "/safe/mail"}) String change(@RequestParam String to) { MAIL.put("u1", to); return "바뀜"; }
    @GetMapping("/safe/mail-by-link") String byLink(@RequestParam String to) { MAIL.put("u1", to); return "바뀜"; }
    @GetMapping("/mail") String mail() { return MAIL.getOrDefault("u1", "u1@home.test"); }
    @GetMapping("/seed") String seed(jakarta.servlet.http.HttpServletResponse res) {     // 시험을 시작할 때 토큰 쿠키를 굽고 메일을 되돌려요
        MAIL.clear(); res.addHeader("Set-Cookie", "at=" + ride.Mint.access(key, "u1", "rental.read") + "; Path=/; Secure; HttpOnly; SameSite=None"); return "ok";
    }
    @GetMapping("/csrf") String csrf(CsrfToken t) { return t.getToken(); }
    @GetMapping("/start") String start() { return "start"; }
}
