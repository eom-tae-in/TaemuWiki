package lab;

import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 비밀번호를 받지 않는 화면. 누구인지는 토큰 서버가 준 ID 토큰으로 알아요. */
@SpringBootApplication
@RestController
public class App {
    @Value("${SITE}") String site;

    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Bean SecurityFilterChain chain(HttpSecurity http, ClientRegistrationRepository repo, @Value("${LOGOUT:here}") String logout) throws Exception {
        http.authorizeHttpRequests(a -> a.requestMatchers("/up").permitAll().anyRequest().authenticated())
            .oauth2Login(Customizer.withDefaults());
        if (logout.equals("everywhere")) {                    // 로그아웃할 때 토큰 서버에도 알려요
            var handler = new OidcClientInitiatedLogoutSuccessHandler(repo);
            handler.setPostLogoutRedirectUri("{baseUrl}/up");
            http.logout(l -> l.logoutSuccessHandler(handler));
        }
        return http.build();
    }

    @GetMapping("/up") String up() { return site; }

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    String home(@AuthenticationPrincipal OidcUser user, org.springframework.security.web.csrf.CsrfToken csrf) {
        return "<!doctype html><title>" + site + "</title><h1>" + site + ": " + user.getSubject() + "</h1>"
            + "<form method=post action=/logout><input type=hidden name=_csrf value=" + csrf.getToken() + "><button>로그아웃</button></form>";
    }

    /** 배우려고 보여 주는 것이에요. 실제 화면에는 토큰을 내보내지 않아요. */
    @GetMapping("/tokens")
    Map<String, Object> tokens(@AuthenticationPrincipal OidcUser user, @RegisteredOAuth2AuthorizedClient("company") OAuth2AuthorizedClient c) {
        return new TreeMap<>(Map.of("id", user.getIdToken().getTokenValue(), "access", c.getAccessToken().getTokenValue()));
    }
}
