package ch16;

import static kit.Kit.*;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;

/** 세션의 하루. 만들어지고, 번호가 바뀌고, 쉬다가 끝나고, 오래돼서 끝나고, 로그아웃으로 끝나요. */
public class SessionLife {
    static final String PASSWORD = UUID.randomUUID().toString();

    // #region absolute
    /** 계속 쓰고 있어도 로그인한 지 오래되면 끝내요. */
    static class TooOld extends OncePerRequestFilter {
        final long limit; TooOld(long seconds) { limit = seconds * 1000; }

        @Override protected void doFilterInternal(HttpServletRequest req,
                HttpServletResponse res, FilterChain next)
                throws ServletException, IOException {
            var session = req.getSession(false);
            Object at = session == null ? null : session.getAttribute("loginAt");
            if (at != null && System.currentTimeMillis() - (long) at > limit) {
                session.invalidate();
                SecurityContextHolder.clearContext();
            }
            next.doFilter(req, res);
        }
    }
    // #endregion

    @Boot @RestController static class App {
        @Bean UserDetailsService people() { return new InMemoryUserDetailsManager(User.withUsername("u1").password("{noop}" + PASSWORD).build()); }
        @Bean SecurityFilterChain door(HttpSecurity http, Environment env) throws Exception {
            int idle = env.getProperty("lab.idle", int.class, 600), old = env.getProperty("lab.old", int.class, 600), many = env.getProperty("lab.many", int.class, -1); boolean fix = env.getProperty("lab.fixed", boolean.class, false);
            http.authorizeHttpRequests(a -> a.requestMatchers("/csrf").permitAll().anyRequest().authenticated())
                    // #region login
                    .formLogin(f -> f.successHandler((req, res, who) -> {
                        var session = req.getSession();
                        session.setMaxInactiveInterval(idle);        // 쉰 지 얼마면 끝낼까(초)
                        session.setAttribute("loginAt", System.currentTimeMillis());
                        res.sendRedirect("/me");
                    }))
                    .addFilterBefore(new TooOld(old), AuthorizationFilter.class)
                    // #endregion
                    .sessionManagement(s -> { if (fix) s.sessionFixation(x -> x.none()); if (many > 0) s.maximumSessions(many); });
            return http.build();
        }
        @GetMapping("/csrf") String csrf(CsrfToken t, jakarta.servlet.http.HttpSession s) { return t.getToken(); }
        @GetMapping("/me") String me(Authentication who) { return who.getName(); }
    }
    static Web.Reply login(Web.Caller c) { return c.post("/login", Map.of("username", "u1", "password", PASSWORD, "_csrf", c.get("/csrf").body())); }
    static String me(Web.Caller c) { var r = c.get("/me"); return r.status() == 200 ? (r.body().startsWith("This session") ? "끝난 세션" : "u1") : r.status() + " " + (r.goesTo().isEmpty() ? "" : r.goesTo()); }
    static Web.Caller copy(Web.Server s, Web.Caller from) { var c = s.caller(); c.cookies.putAll(from.cookies); return c; }

    public static void main(String[] args) throws Exception {
        int[] w = {44, 30};
        try (var s = Web.start(App.class)) {
            row(w, "로그인부터 로그아웃까지", "결과"); var c = s.caller(); c.get("/csrf"); String before = c.cookies.get("JSESSIONID"); var old = copy(s, c);
            row(w, "로그인 전에도 세션 번호가 있나", before != null ? "있음" : "없음"); login(c); row(w, "로그인 뒤 번호가 바뀌었나", !before.equals(c.cookies.get("JSESSIONID")) ? "바뀜" : "그대로");
            row(w, "새 번호로 /me", me(c)); row(w, "옛 번호로 /me", me(old)); var kept = copy(s, c);
            c.post("/logout", Map.of("_csrf", c.get("/csrf").body())); row(w, "로그아웃 뒤, 적어 둔 번호로 /me", me(kept));
        }
        try (var idle = Web.start(App.class, "lab.idle=2"); var old = Web.start(App.class, "lab.idle=2", "lab.old=4")) {
            say(""); row(w, "2초 쉬면 끝(유휴 만료)", "");
            var a = idle.caller(); var b = idle.caller(); var c = old.caller(); login(a); login(b); login(c); String busy = "", limited = "";
            for (int i = 1; i <= 6; i++) { nap(1000); busy = me(b); limited += (i > 1 ? "," : "") + (me(c).equals("u1") ? "됨" : "끝"); if (i == 3) row(w, "3초 쉬고 /me", me(a)); }
            row(w, "1초마다 부르며 6초", busy + " (안 끝나요)"); row(w, "4초가 지나면 끝(절대 만료)도 켬, 1초마다", limited);
        }
        try (var one = Web.start(App.class, "lab.many=1")) { say(""); var phone = one.caller(); var pc = one.caller(); login(phone); login(pc); row(w, "한 번에 한 곳만: PC로 로그인한 뒤 PC", me(pc)); row(w, "그때 휴대전화", me(phone)); }
        for (boolean fixed : new boolean[]{true, false}) try (var s = Web.start(App.class, "lab.fixed=" + fixed)) {
            var thief = s.caller(); thief.get("/csrf"); var victim = copy(s, thief); login(victim);          // 도둑이 자기 번호를 u1의 브라우저에 심었어요
            if (fixed) say(""); row(w, fixed ? "번호를 그대로 둠: 도둑이 심은 번호로 /me" : "번호를 바꿈(처음 값): 심은 번호로 /me", me(thief));
        }
    }
}
