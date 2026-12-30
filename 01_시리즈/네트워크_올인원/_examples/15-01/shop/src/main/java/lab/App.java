package lab;

import java.util.List;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.security.config.Customizer.withDefaults;

/** 자전거 가게. mina와 jun은 손님, boss는 사장이에요 */
@SpringBootApplication
@RestController
public class App {
    record Order(int id, String owner, String bike) { }

    private static final List<Order> ORDERS = List.of(new Order(1, "mina", "산악 자전거"), new Order(2, "jun", "전기 자전거"));
    private static final PasswordEncoder HASH = new BCryptPasswordEncoder();
    private static final Map<String, String> MEMBERS = Map.of("mina", HASH.encode("mina-pw"), "jun", HASH.encode("jun-pw"), "boss", HASH.encode("boss-pw"));

    @Bean
    SecurityFilterChain chain(HttpSecurity http) throws Exception {
        return http.csrf(c -> c.disable())                                  // curl로 부르는 실습이라 꺼요. 쿠키로 로그인하는 화면이라면 켜요(14-07)
            .httpBasic(withDefaults())                                      // 요청마다 이름과 비밀번호(15-02)
            .addFilterBefore(new Keys.KeyFilter(), BasicAuthenticationFilter.class)         // API Key(15-02)
            .formLogin(f -> f.successHandler((q, r, who) -> r.setStatus(204)).failureHandler((q, r, e) -> r.sendError(401)))       // 세션(15-03)
            .logout(l -> l.logoutSuccessHandler((q, r, who) -> r.setStatus(204)))
            .sessionManagement(s -> {
                if ("none".equals(System.getenv("FIXATION"))) s.sessionFixation(f -> f.none());           // 하면 안 되는 예
                if ("1".equals(System.getenv("DEVICES")))                                                 // 한 사람이 한 기기만
                    s.maximumSessions(1).expiredSessionStrategy(e -> e.getResponse().setStatus(401)); })
            .exceptionHandling(e -> e.authenticationEntryPoint(new BasicAuthenticationEntryPoint() {{ setRealmName("shop"); }}))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/careless-login").permitAll()
                .requestMatchers("/sales").hasRole("BOSS")                  // 역할로 막아요
                .requestMatchers(POST, "/orders").hasAnyAuthority("ROLE_GUEST", "SCOPE_orders:write")
                .requestMatchers("/keys/**").hasRole("GUEST")               // 키로는 새 키를 못 만들어요
                .anyRequest().authenticated())
            .build();
    }

    /** 세션이 사라진 것을 스프링 시큐리티에 알려요. 기기 수를 셀 때 필요해요 */
    @Bean
    HttpSessionEventPublisher sessionEvents() { return new HttpSessionEventPublisher(); }

    @Bean
    PasswordEncoder passwordEncoder() { return HASH; }

    @Bean
    UserDetailsService users() {
        return new InMemoryUserDetailsManager(MEMBERS.entrySet().stream().map(m ->
            User.withUsername(m.getKey()).password(m.getValue()).roles(m.getKey().equals("boss") ? "BOSS" : "GUEST").build()).toList());
    }

    /** 지금 누구인지 */
    @GetMapping("/me")
    Map<String, Object> me(Authentication who) {
        return Map.of("name", who.getName(), "roles", who.getAuthorities().stream().map(a -> a.getAuthority()).filter(r -> !r.startsWith("FACTOR_")).toList());
    }

    @GetMapping("/sales")
    String sales() { return "오늘 매출 120,000원"; }

    @PostMapping("/orders")
    ResponseEntity<String> buy(Authentication who) { return ResponseEntity.status(201).body(who.getName() + "의 주문을 받았어요"); }

    /** 내 주문만 찾아요. 남의 것이면 없는 것과 똑같이 404예요 */
    @GetMapping("/orders/{id}")
    Order order(@PathVariable int id, Authentication who) {
        return ORDERS.stream().filter(o -> o.id() == id && o.owner().equals(who.getName())).findFirst()
            .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }

    /** 하면 안 되는 예: 로그인만 했으면 누구의 주문이든 줘요 */
    @GetMapping("/careless/orders/{id}")
    Order careless(@PathVariable int id) {
        return ORDERS.stream().filter(o -> o.id() == id).findFirst().orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }

    /** 하면 안 되는 예: 없는 이름이면 비밀번호를 견주지 않고 바로 답해요. 걸린 시간으로 가입 여부가 드러나요 */
    @GetMapping("/careless-login")
    ResponseEntity<String> login(@RequestParam String name, @RequestParam String pw) {
        String hash = MEMBERS.get(name);
        return hash != null && HASH.matches(pw, hash) ? ResponseEntity.ok("환영해요") : ResponseEntity.status(401).body("이름이나 비밀번호가 틀렸어요");
    }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}
