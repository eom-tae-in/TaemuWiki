package lab;

import java.io.IOException;
import java.util.Set;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;

/** 연습용 은행. GUARD=none 방어 없음, token 스프링의 CSRF 토큰, site 브라우저가 알려 주는 Sec-Fetch-Site, both 둘 다 */
@SpringBootApplication
@RestController
public class App {
    private static final String GUARD = System.getenv().getOrDefault("GUARD", "none");
    private static final boolean TOKEN = GUARD.equals("token") || GUARD.equals("both");
    private static final String PAID = "/paid";                       // 결제사가 결과를 POST로 보내는 주소만 예외로 둬요

    @Bean
    SecurityFilterChain chain(HttpSecurity http) throws Exception {
        http.csrf(c -> { if (TOKEN) c.ignoringRequestMatchers(PAID); else c.disable(); });
        if (GUARD.equals("site") || GUARD.equals("both")) http.addFilterBefore(new SameOriginOnly(), CsrfFilter.class);
        return http.authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }

    /** 상태를 바꾸는 요청은 우리 화면에서 온 것만 받아요 */
    static class SameOriginOnly extends OncePerRequestFilter {
        private static final Set<String> READ = Set.of("GET", "HEAD", "OPTIONS");

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain next) throws ServletException, IOException {
            String site = req.getHeader("Sec-Fetch-Site"), origin = req.getHeader("Origin");
            boolean ours = site != null ? site.equals("same-origin") || site.equals("none")      // none은 사용자가 주소창에서 직접 연 것
                                        : ("https://" + req.getServerName()).equals(origin);     // 옛 브라우저는 Origin으로
            if (READ.contains(req.getMethod()) || req.getRequestURI().equals(PAID) || ours) next.doFilter(req, res);
            else res.sendError(403);
        }
    }

    /** 로그인한 셈 치고 100원을 넣어 줘요 */
    @GetMapping("/login")
    String login(HttpSession session) { session.setAttribute("money", 100); return "로그인함"; }

    @GetMapping("/money")
    Object money(HttpSession session) { return session.getAttribute("money"); }

    @GetMapping(value = "/", produces = "text/html")
    String page(HttpServletRequest req) {
        var token = TOKEN ? (CsrfToken) req.getAttribute(CsrfToken.class.getName()) : null;
        return "<!doctype html><link rel=icon href='data:,'><form method=post action=/send>"
            + (token == null ? "" : "<input type=hidden name=" + token.getParameterName() + " value='" + token.getToken() + "'>") + "<button>보내기</button></form>";
    }

    @PostMapping("/send")
    ResponseEntity<String> send(HttpServletRequest req) { return take(req.getSession(false)); }

    /** 하면 안 되는 예: GET으로 상태를 바꿔요 */
    @GetMapping("/send-by-link")
    ResponseEntity<String> link(HttpServletRequest req) { return take(req.getSession(false)); }

    /** 결제사가 보낸 결과. 세션을 안 건드리고, 결과만 저장한 뒤 우리 화면으로 옮겨요 */
    @PostMapping(PAID)
    ResponseEntity<Void> paid() { return ResponseEntity.status(303).location(java.net.URI.create("/money")).build(); }

    private ResponseEntity<String> take(HttpSession session) {       // 쿠키가 없으면 null이에요. 여기서 새 세션을 만들면 원래 로그인이 덮여요
        if (session == null || !(session.getAttribute("money") instanceof Integer money)) return ResponseEntity.status(401).body("로그인 안 됨");
        session.setAttribute("money", money - 10);
        return ResponseEntity.ok("10원 보냄");
    }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}
