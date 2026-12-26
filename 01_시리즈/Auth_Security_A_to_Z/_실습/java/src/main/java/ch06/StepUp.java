package ch06;

import static kit.Kit.*;

import java.time.Duration;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.security.authorization.AuthorizationManagerFactories;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.PortalDoor;

/** 같은 로그인으로 어떤 일은 되고, 어떤 일은 방금 확인한 비밀번호가 필요해요. */
public class StepUp {
    static final Duration FRESH = Duration.ofSeconds(2);       // 실험이라서 짧아요. 진짜라면 몇 분

    @Boot @Import({PortalDoor.class, Pages.class})
    static class App {
        // #region rules
        @Bean @Order(1) SecurityFilterChain byTask(HttpSecurity http) throws Exception {
            var recently = AuthorizationManagerFactories.multiFactor()
                    .requireFactor(f -> f.passwordAuthority().validDuration(FRESH))
                    .build();
            return http.securityMatcher("/map", "/my/**", "/login")
                    .authorizeHttpRequests(a -> a
                            .requestMatchers("/map").permitAll()            // 공개 지도
                            .requestMatchers("/my/rentals").authenticated() // 로그인만
                            .requestMatchers("/my/link-account")            // 방금 확인
                                .access(recently.authenticated())
                            .anyRequest().denyAll())
                    .formLogin(Customizer.withDefaults()).build();
        }
        // #endregion
    }
    @RestController static class Pages {
        @GetMapping({"/map", "/my/rentals", "/my/link-account"}) String ok(Authentication a) {
            return a == null ? "" : String.join(",", a.getAuthorities().stream().filter(FactorGrantedAuthority.class::isInstance).map(Object::toString).toList());
        }
    }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            var guest = server.caller(); var u1 = server.caller();
            int[] w = {24, 16, 16, 18};
            row(w, "때", "지도", "내 대여", "계정 연결");
            show(w, "로그인 전", guest);
            PortalDoor.login(u1, "u1"); show(w, "로그인 직후", u1);
            nap(2300); show(w, "2.3초 뒤", u1);
            String asked = u1.get("/my/link-account").header("Location");
            PortalDoor.login(u1, "u1"); show(w, "비밀번호를 다시 확인", u1);
            say("");
            say("2.3초 뒤에 보낸 곳: %s?factor.type=%s&factor.reason=%s", "/login", Web.query(asked, "factor.type"), Web.query(asked, "factor.reason"));
        }
    }
    static void show(int[] w, String when, Web.Caller c) { row(w, when, word(c.get("/map")), word(c.get("/my/rentals")), word(c.get("/my/link-account"))); }
    static String word(Web.Reply r) { return r.status() == 302 ? "302 로그인" : "" + r.status(); }
}
