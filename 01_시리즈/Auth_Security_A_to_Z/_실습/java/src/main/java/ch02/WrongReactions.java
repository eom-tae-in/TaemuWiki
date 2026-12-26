package ch02;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.function.Supplier;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.Mint;
import ride.Ride;

/** 거절을 잘못 읽는 두 가지 앱과 고친 앱. */
public class WrongReactions {
    @RestController static class Mine { @GetMapping({"/portal/mine", "/fixed/mine"}) String mine() { return "{\"rentals\":1}"; } }

    @Boot @Import({Ride.class, Mine.class})
    static class App {
        @Bean @Order(-2) SecurityFilterChain before(HttpSecurity http) throws Exception {
            return http.securityMatcher("/portal/mine").authorizeHttpRequests(a -> a.anyRequest().authenticated()).formLogin(f -> f.loginPage("/login")).build();
        }
        // #region fixed
        @Bean @Order(-1) SecurityFilterChain fixed(HttpSecurity http) throws Exception {
            var json = new MediaTypeRequestMatcher(MediaType.APPLICATION_JSON);
            var say401 = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
            json.setUseEquals(true);
            return http.securityMatcher("/fixed/mine")
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .formLogin(f -> f.loginPage("/login"))
                    .exceptionHandling(e -> e
                            .defaultAuthenticationEntryPointFor(say401, json))
                    .build();
        }
        // #endregion
    }

    // #region retry
    /** 토큰을 새로 받으면 나을 거절인지 보고 다시 해요. 최대 한 번이에요. */
    static int careful(Supplier<Web.Reply> call, Runnable refresh) {
        var r = call.get();
        boolean stale = r.status() == 401
                && r.header("WWW-Authenticate").contains("invalid_token");
        if (!stale) return 1;                    // 403은 다시 해도 똑같아요
        refresh.run(); call.get();
        return 2;
    }
    // #endregion
    static int stubborn(Supplier<Web.Reply> call, Runnable refresh) {
        for (int tries = 1; tries <= 20; tries++) { if (call.get().status() < 400) return tries; refresh.run(); }
        return 20;
    }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            say("# 화면 속 스크립트가 데이터를 달라고 했는데 로그인이 풀려 있어요");
            for (String path : new String[]{"/portal/mine", "/fixed/mine"}) {
                var c = server.caller(); var r = c.get(path, "Accept", "application/json"); var last = r;
                if (r.status() == 302) last = c.get(r.header("Location"));       // 브라우저의 fetch는 이동을 저절로 따라가요
                String seen = last.header("Content-Type").split(";")[0];
                row(new int[]{16, 8, 14}, path, r.status(), last == r ? "그대로" : "이동 뒤 " + last.status(), "받은 것 " + (seen.isEmpty() ? "없음" : seen));
            }
            say("");
            say("# 범위가 모자란 403을 받은 앱");
            var key = server.get(JwtEncoder.class); var app = server.caller(); int[] fresh = {0};
            Supplier<Web.Reply> call = () -> app.with(Mint.access(key, "u1", READ)).post("/api/tenants/A/rentals/R1/return-requests");
            say("뭐든 다시 하는 앱: 요청 %d번, 토큰 새로 받기 %d번 (스무 번에서 멈춤)", stubborn(call, () -> fresh[0]++), fresh[0]);
            fresh[0] = 0;
            say("까닭을 읽는 앱:    요청 %d번, 토큰 새로 받기 %d번", careful(call, () -> fresh[0]++), fresh[0]);
        }
    }
}
