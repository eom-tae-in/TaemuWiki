package ch29;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.Map;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.InMemoryOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import ride.*;

/** 코드 하나를 토큰으로 바꾸는 여러 가지 길. 코드의 수명은 빨리 보려고 2초로 줄였어요(처음 값은 5분). */
public class CodeOnce {
    @kit.Boot @Import(Ride.class) static class App {
        // #region client
        @Bean @Primary RegisteredClientRepository known() {
            var mobile = Issuer.mobile().tokenSettings(TokenSettings.builder()
                    .authorizationCodeTimeToLive(Duration.ofSeconds(2)).build());
            var other = Issuer.mobile().id("other").clientId("other-app");
            return new InMemoryRegisteredClientRepository(
                    mobile.build(), other.build());
        }
        // #endregion
        @Bean @org.springframework.core.annotation.Order(0) org.springframework.security.web.SecurityFilterChain errors(org.springframework.security.config.annotation.web.builders.HttpSecurity http) throws Exception { return http.securityMatcher(q -> q.getDispatcherType() == jakarta.servlet.DispatcherType.ERROR).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }   // 오류 화면은 막지 않아요
        @Bean OAuth2AuthorizationService ledger() { return new InMemoryOAuth2AuthorizationService(); }
    }
    static final int[] W = {46, 6, 24};
    static Web.Server s; static Web.Caller browser;

    static Web.Reply swap(String what, long wait, Consumer<Map<String, String>> change) {
        var trip = new Trip(); String code = trip.go(browser).query("code"); nap(wait); var form = trip.swap(code); change.accept(form); var r = s.caller().post("/oauth2/token", form); show(what, r); return r;
    }
    static void show(String what, Web.Reply r) { String e = field(r.body(), "error"); row(W, what, r.status(), e == null ? r.status() == 200 ? "토큰을 받음" : "-" : e); }

    // #region compare
    static final Map<String, BiPredicate<String, String>> WAYS = Map.of(
            "앞부분만", (ours, asked) -> asked.startsWith(
                    ours.replace("/callback", "")),   // https://…test까지
            "호스트만", (ours, asked) -> URI.create(asked).getHost()
                    .equals(URI.create(ours).getHost()),
            "글자까지", String::equals);
    // #endregion

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            s = server; browser = s.caller(); PortalDoor.login(browser, "u1"); row(W, "코드를 토큰으로 바꾸기", "답", "결과");
            var trip = new Trip(); String code = trip.go(browser).query("code"); var first = s.caller().post("/oauth2/token", trip.swap(code)); show("처음 한 번", first); show("같은 코드를 한 번 더", s.caller().post("/oauth2/token", trip.swap(code)));
            swap("돌아갈 주소를 다르게 적음", 0, f -> f.put("redirect_uri", CALLBACK + "2")); swap("다른 앱이 가져와서 바꿈", 0, f -> f.put("client_id", "other-app")); swap("verifier가 다름", 0, f -> f.put("code_verifier", random())); swap("코드가 끝난 뒤(2초)", 2300, f -> { });
            String access = field(first.body(), "access_token"); var kept = s.get(OAuth2AuthorizationService.class).findByToken(access, OAuth2TokenType.ACCESS_TOKEN);
            say(""); row(W, "두 번 쓴 코드로 먼저 받은 토큰", "답", ""); row(W, "인가 서버의 장부", kept.getAccessToken().isInvalidated() ? "무효" : "유효"); row(W, "대여 API(서명과 기한만 봄)", s.caller().with(access).get("/api/tenants/A/rentals/R1").status());
            say(""); var bad = new Trip(); bad.ask.put("redirect_uri", "https://client.example.test.evil.example/callback"); var r = bad.go(browser); row(W, "등록 안 한 주소로 돌아가겠다고 함", "답", ""); row(W, "인가 서버", r.status(), r.header("Location").isEmpty() ? "그 주소로 보내지 않음" : r.goesTo());
        }
        say(""); int[] w = {52, 10, 10, 8}; var ways = List.of("앞부분만", "호스트만", "글자까지"); row(w, "등록한 주소 …/callback과 견주는 방법", ways.get(0), ways.get(1), ways.get(2)); String ours = CALLBACK;
        for (String asked : List.of(ours, "https://client.example.test.evil.example/callback", "https://client.example.test/open?to=evil", "http://client.example.test/callback")) { var c = ways.stream().map(k -> WAYS.get(k).test(ours, asked) ? "통과" : "거절").toList(); row(w, asked, c.get(0), c.get(1), c.get(2)); }
    }
}
