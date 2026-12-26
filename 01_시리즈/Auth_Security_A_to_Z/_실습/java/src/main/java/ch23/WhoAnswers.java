package ch23;

import static kit.Kit.*;
import static ride.Ride.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import kit.Boot;
import kit.Trace;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import ride.Keys;
import ride.Mint;

/** 거절은 어디서 생겨서 누가 답으로 바꾸나요? 모든 예외를 잡는 처리기가 있을 때와 없을 때를 견줘요. */
public class WhoAnswers {
    @Service static class Work { @PreAuthorize("hasAuthority('SCOPE_rental.return')") public String close() { return "반납"; } public String boom() { throw new IllegalStateException("db.internal 접속 실패"); } }

    @Boot @Import({Keys.class, Trace.class, Work.class}) @RestController static class App {
        final Work work; App(Work w) { work = w; }
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return base(http).build(); }
        @GetMapping("/read") String read() { return "읽음"; }
        @GetMapping("/close") String close() { return work.close(); }
        @GetMapping("/boom") String boom() { return work.boom(); }
    }
    static HttpSecurity base(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.requestMatchers("/url").hasAuthority("SCOPE_rental.return").anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).csrf(c -> c.disable()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)); }

    // #region swallow
    /** "모르는 오류는 모두 500으로" 처리하려던 코드예요. */
    @RestControllerAdvice static class CatchAll {
        @ExceptionHandler(Exception.class)
        ResponseEntity<String> any(Exception e) {
            return ResponseEntity.status(500).body("서버 오류: " + e.getMessage());
        }
    }
    // #endregion
    // #region careful
    /** 보안 예외는 되던져서 필터가 답하게 하고, 나머지는 까닭을 숨겨요. */
    @RestControllerAdvice static class Careful {
        @ExceptionHandler({AccessDeniedException.class,
                           AuthenticationException.class})
        void leave(RuntimeException e) { throw e; }

        @ExceptionHandler(Exception.class)
        ProblemDetail any(Exception e) {
            String id = UUID.randomUUID().toString();     // 기록에서 찾을 번호
            LOG.error("사건 {}", id, e);
            var p = ProblemDetail.forStatusAndDetail(
                    HttpStatus.INTERNAL_SERVER_ERROR, "잠시 뒤에 다시 해 주세요");
            p.setProperty("incident", id);
            return p;
        }
    }
    // #endregion
    static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(WhoAnswers.class);

    // #region writer
    /** 표준 머리글은 스프링에 맡기고, 본문만 우리 모양으로 써요. */
    static void write(HttpServletRequest req, HttpServletResponse res,
                      String code) throws IOException {
        res.setContentType("application/problem+json;charset=UTF-8");
        res.getWriter().write("""
                {"status":%d,"code":"%s"}""".formatted(res.getStatus(), code));
    }
    static HttpSecurity answers(HttpSecurity http) throws Exception {
        var entry = new BearerTokenAuthenticationEntryPoint();
        var denied = new BearerTokenAccessDeniedHandler();
        return http.oauth2ResourceServer(r -> r
                .authenticationEntryPoint((req, res, e) -> {
                    entry.commence(req, res, e);
                    write(req, res, "LOGIN_REQUIRED");
                })
                .accessDeniedHandler((req, res, e) -> {
                    denied.handle(req, res, e);
                    write(req, res, "NOT_ALLOWED");
                }));
    }
    // #endregion
    @Boot @Import({Keys.class, Trace.class, Work.class, Careful.class}) @RestController static class Better extends App { Better(Work w) { super(w); } @Override @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return answers(base(http.authorizeHttpRequests(a -> a.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()))).build(); } }
    @Import(CatchAll.class) @Boot static class WithCatchAll extends App { WithCatchAll(Work w) { super(w); } }

    public static void main(String[] args) {
        int[] w = {28, 5, 20, 24};
        for (var app : new Class<?>[]{App.class, WithCatchAll.class, Better.class}) try (var s = Web.start(new Class<?>[]{app}, "spring.web.error.include-message=never")) {
            var key = s.get(JwtEncoder.class); var u1 = s.caller().with(Mint.access(key, "u1", READ));
            say(app == App.class ? "# 스프링의 처음 동작" : app == WithCatchAll.class ? "# 모든 예외를 잡는 처리기를 더함" : "# 보안 예외는 되던지고, 본문은 우리 모양으로");
            row(w, "거절이 생긴 곳", "답", "마지막으로 간 곳", "본문");
            show(w, "토큰 필터: 망가진 토큰", s.caller().with("x.y.z").get("/read")); show(w, "주소의 문: 토큰 없음", s.caller().get("/read")); show(w, "주소의 문: 범위 모자람", u1.get("/url")); show(w, "메서드의 문: 범위 모자람", u1.get("/close")); show(w, "업무 코드의 오류", u1.get("/boom"));
            show(w, "방화벽: 이상한 주소(//)", u1.get("/a//read"));
            say("");
        }
    }
    /** 본문에서 볼 것만: 우리 코드 이름이나 설명, 아니면 앞머리. */
    static String brief(String b) {
        if (b.isEmpty()) return "없음";
        for (String k : new String[]{"code", "detail"}) { var m = java.util.regex.Pattern.compile("\"" + k + "\":\"([^\"]*)\"").matcher(b); if (m.find()) return "JSON: " + m.group(1); }
        return b.startsWith("{") ? "JSON: status만" : b;
    }
    static void show(int[] w, String what, Web.Reply r) {
        var seen = Trace.take(); String at = seen.isEmpty() ? "필터 앞" : seen.contains("컨트롤러 쪽으로") ? "컨트롤러" : seen.getLast().replace("AuthenticationFilter", "…Filter"); String body = r.body().replaceAll("[0-9a-f-]{36}", "…").replaceAll("\"timestamp\":\"[^\"]*\",?", "").strip(); row(w, what, r.status(), at, brief(body));
    }
}
