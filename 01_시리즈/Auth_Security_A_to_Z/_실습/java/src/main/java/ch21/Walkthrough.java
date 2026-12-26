package ch21;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.*;
import kit.Boot;
import kit.Trace;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.Mint;
import ride.PortalDoor;
import ride.Ride;

/** 요청 하나가 들어와서 나갈 때까지. 앞 표는 필터, 뒤 기록은 로그인 안에서 부른 것들이에요. */
public class Walkthrough {
    static final String PASSWORD = UUID.randomUUID().toString();
    static final List<String> LOG = Collections.synchronizedList(new ArrayList<>());
    static void note(String s) { LOG.add(s); }

    @Boot @Import({Ride.class, Trace.class}) static class Doors { }

    @Boot @RestController static class Inside {
        final PasswordEncoder bcrypt = new BCryptPasswordEncoder(4); final String kept = bcrypt.encode(PASSWORD);

        // #region parts
        /** 회원을 찾는 일만 해요. 비밀번호가 맞는지는 몰라요. */
        UserDetailsService people() {
            return name -> {
                note("  UserDetailsService: " + name + "을 찾음");
                if (!name.equals("u1")) throw new UsernameNotFoundException("없음");
                return User.withUsername(name).password(kept).roles("RIDER").build();
            };
        }

        /** 묶는 일을 해요. 방법(Provider) 여러 개를 차례로 물어봐요. */
        AuthenticationManager manager(PasswordEncoder encoder) {
            var byPassword = new DaoAuthenticationProvider(people());
            byPassword.setPasswordEncoder(encoder);
            var manager = new ProviderManager(byPassword);
            return ask -> {
                note("AuthenticationManager: 받은 표 " + show(ask));
                Authentication answer = manager.authenticate(ask);
                note("AuthenticationManager: 내준 표 " + show(answer));
                return answer;
            };
        }
        // #endregion
        static String show(Authentication a) { return a.getName() + ", 확인됨=" + a.isAuthenticated() + ", 비밀번호 " + (a.getCredentials() == null ? "지워짐" : "있음") + "\n    권한 " + a.getAuthorities().stream().map(x -> x.getAuthority()).sorted().toList(); }

        PasswordEncoder noisy() { return new PasswordEncoder() { public String encode(CharSequence s) { return bcrypt.encode(s); } public boolean matches(CharSequence s, String k) { boolean ok = bcrypt.matches(s, k); note("  PasswordEncoder: 견줌 → " + (ok ? "맞음" : "틀림")); return ok; } }; }
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            var box = new HttpSessionSecurityContextRepository() {
                @Override public void saveContext(SecurityContext c, jakarta.servlet.http.HttpServletRequest q, jakarta.servlet.http.HttpServletResponse r) { note("SecurityContextRepository: 세션에 " + c.getAuthentication().getName() + "을 넣음"); super.saveContext(c, q, r); }
                @Override public org.springframework.security.core.context.DeferredSecurityContext loadDeferredContext(jakarta.servlet.http.HttpServletRequest q) {
                    var later = super.loadDeferredContext(q); return new org.springframework.security.core.context.DeferredSecurityContext() { public SecurityContext get() { var c = later.get(); if (q.getAttribute("told") == null) { q.setAttribute("told", 1); note("SecurityContextRepository: 세션에서 꺼냄 → " + (c.getAuthentication() == null ? "비어 있음" : c.getAuthentication().getName())); } return c; } public boolean isGenerated() { return later.isGenerated(); } };
                }
            };
            return http.authenticationManager(manager(noisy())).securityContext(c -> c.securityContextRepository(box)).authorizeHttpRequests(a -> a.requestMatchers("/csrf").permitAll().anyRequest().access((who, q) -> { note("AuthorizationFilter: 물어봄"); return new org.springframework.security.authorization.AuthorizationDecision(who.get().isAuthenticated() && !(who.get() instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)); })).formLogin(Customizer.withDefaults()).build();
        }
        @GetMapping("/csrf") String csrf(CsrfToken t) { return t.getToken(); }
        @GetMapping("/me") String me(Authentication a) { note("컨트롤러: " + a.getName()); return a.getName(); }
    }

    static void line(int[] w, String name, java.util.stream.Stream<String> cells) { row(w, java.util.stream.Stream.concat(java.util.stream.Stream.of(name), cells).toArray()); }
    public static void main(String[] args) {
        try (var s = Web.start(Doors.class)) {
            var c = s.caller(); String csrf = PortalDoor.csrf(c); var names = List.of("SecurityContextHolderFilter", "HeaderWriterFilter", "CorsFilter", "CsrfFilter", "LogoutFilter", "UsernamePasswordAuthenticationFilter", "BearerTokenAuthenticationFilter", "RequestCacheAwareFilter", "AnonymousAuthenticationFilter", "SessionManagementFilter", "ExceptionTranslationFilter", "AuthorizationFilter", "컨트롤러 쪽으로");
            var runs = new LinkedHashMap<String, List<String>>(); String r1 = "/api/tenants/A/rentals/R1";
            Trace.take(); c.post("/login", Map.of("username", "u1", "password", PortalDoor.PASSWORD, "_csrf", csrf)); runs.put("POST 로그인", Trace.take());
            c.get("/portal"); runs.put("화면 열기", Trace.take()); s.caller().with(Mint.access(s.get(JwtEncoder.class), "u1", READ)).get(r1); runs.put("API+토큰", Trace.take()); s.caller().get(r1); runs.put("API 맨손", Trace.take());
            int[] w = {38, 13, 11, 10, 10}; line(w, "필터(위에서 아래로)", runs.keySet().stream());
            for (String n : names) line(w, n, runs.values().stream().map(v -> !v.contains(n) ? "-" : n.equals(v.getLast()) ? "여기까지" : "지남"));
        }
        try (var s = Web.start(Inside.class)) {
            var c = s.caller(); String csrf = c.get("/csrf").body(); LOG.clear();
            say(""); say("# 로그인 요청 하나"); c.post("/login", Map.of("username", "u1", "password", PASSWORD, "_csrf", csrf)); LOG.forEach(l -> say(l)); LOG.clear();
            say(""); say("# 다음 요청 GET /me"); c.get("/me"); LOG.forEach(l -> say(l)); LOG.clear();
        }
    }
}
