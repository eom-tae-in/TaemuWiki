package ch20;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.List;
import kit.Boot;
import kit.Trace;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.Mint;
import ride.Ride;

/** 요청 하나는 문 하나만 지나요. 어느 문을 골랐고, 거기서 어디까지 갔나요? */
public class WhichChain {
    @Boot @Import({Ride.class, Trace.class}) static class App { }

    // #region pick
    /** 위에서부터 물어보고, 처음 "내 것"이라고 한 문 하나만 써요. */
    static int pick(FilterChainProxy proxy, String method, String path) {
        List<SecurityFilterChain> doors = proxy.getFilterChains();
        for (int i = 0; i < doors.size(); i++)
            if (doors.get(i).matches(new MockHttpServletRequest(method, path)))
                return i + 1;
        return 0;                                   // 아무 문도 안 지나요
    }
    // #endregion

    // #region hidden
    /** /api/** 문이 먼저 서 있으면, 뒤의 관리자 문은 불릴 일이 없어요. */
    @Boot @RestController static class Hidden {
        @Bean @Order(1) SecurityFilterChain api(HttpSecurity http)
                throws Exception {
            return http.securityMatcher("/api/**")
                    .authorizeHttpRequests(a -> a.anyRequest().permitAll())
                    .build();
        }
        @Bean @Order(2) SecurityFilterChain admin(HttpSecurity http)
                throws Exception {
            return http.securityMatcher("/api/admin/**")
                    .authorizeHttpRequests(a -> a.anyRequest().hasRole("ADMIN"))
                    .build();
        }
        @GetMapping("/api/admin/members") String members() { return "회원 목록"; }
        // #endregion
        @GetMapping("/other/health") String other() { return "ok"; }
    }
    /** 순서만 바꾼 판. */
    @Boot @RestController static class Fixed {
        @Bean @Order(1) SecurityFilterChain admin(HttpSecurity http) throws Exception { return http.securityMatcher("/api/admin/**").authorizeHttpRequests(a -> a.anyRequest().hasRole("ADMIN")).build(); }
        @Bean @Order(2) SecurityFilterChain api(HttpSecurity http) throws Exception { return http.securityMatcher("/api/**").authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
        @Bean @Order(3) SecurityFilterChain rest(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().denyAll()).build(); }
        @GetMapping("/api/admin/members") String members() { return "회원 목록"; }
        @GetMapping("/other/health") String other() { return "ok"; }
    }
    /** 모든 요청을 받는 문이 먼저 선 판. */
    @Boot static class Greedy {
        @Bean @Order(1) SecurityFilterChain all(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).build(); }
        @Bean @Order(2) SecurityFilterChain api(HttpSecurity http) throws Exception { return http.securityMatcher("/api/**").authorizeHttpRequests(a -> a.anyRequest().authenticated()).build(); }
    }

    public static void main(String[] args) {
        try (var s = Web.start(App.class)) {
            var proxy = s.app().getBean("springSecurityFilterChain", jakarta.servlet.Filter.class) instanceof FilterChainProxy p ? p : s.get(FilterChainProxy.class); var c = s.caller(); String token = Mint.access(s.get(JwtEncoder.class), "u1", READ);
            say("문 %d개, 필터 수 %s", proxy.getFilterChains().size(), proxy.getFilterChains().stream().map(x -> x.getFilters().size()).toList());
            int[] w = {37, 10, 6, 28}; row(w, "요청", "고른 문", "답", "마지막으로 간 필터");
            for (String[] r : new String[][]{{"GET", "/oauth2/jwks", "인가 서버"}, {"GET", "/api/tenants/A/rentals/R1", "대여 API"}, {"GET", "/portal", "포털"}, {"GET", "/typo", "포털"}, {"GET", "/api/tenants/A/rentals/R1", "대여 API", token}, {"GET", "/api/typo", "대여 API", token}}) {
                Trace.take(); var a = r.length > 3 ? s.caller().with(r[3]).get(r[1]) : c.get(r[1], "Accept", "text/html"); var seen = Trace.take(); String last = seen.isEmpty() ? "" : seen.getLast();
                row(w, r[1] + (r.length > 3 ? " + 토큰" : ""), r[2], a.status(), last); if (pick(proxy, r[0], r[1]) != List.of("인가 서버", "대여 API", "포털").indexOf(r[2]) + 1) throw new IllegalStateException("고른 문이 달라요");
            }
        }
        say(""); int[] w = {30, 30, 24}; row(w, "문의 순서", "로그인 안 하고 관리자 목록", "어느 문에도 없는 주소");
        for (var app : List.of(Hidden.class, Fixed.class)) try (var s = Web.start(app)) { var c = s.caller(); var a = c.get("/api/admin/members"); var b = c.get("/other/health"); row(w, app == Hidden.class ? "넓은 문이 먼저" : "좁은 문이 먼저 + 나머지 닫음", a.status() + (a.body().contains("회원") ? " " + a.body() : ""), b.status() + (b.body().equals("ok") ? " ok" : "")); }
        var err = System.err; System.setErr(new java.io.PrintStream(java.io.OutputStream.nullOutputStream())); String why = "켜짐";
        try (var s = Web.start(Greedy.class)) { } catch (Exception e) { Throwable t = e; while (t.getCause() != null) t = t.getCause(); why = t.getClass().getSimpleName(); } finally { System.setErr(err); }
        say("모든 요청을 받는 문이 먼저면: %s", why.equals("켜짐") ? why : "서버가 안 켜짐(" + why + ")");
    }
}
