package ch31;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import java.util.*;
import java.util.regex.Pattern;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.*;
import ride.*;

/** 한 인가 서버에 네 가지 부르는 쪽을 등록하고, 옛 방식도 함께 물어봐요. */
public class Grants {
    static final String BATCH = random(), TV = random();
    @kit.Boot @Import(Ride.class) static class App {
        // #region clients
        @Bean @Primary RegisteredClientRepository known() {
            var batch = RegisteredClient.withId("batch").clientId("ride-batch")
                    .clientSecret("{noop}" + BATCH)
                    .clientAuthenticationMethod(
                            ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                    .authorizationGrantType(
                            AuthorizationGrantType.CLIENT_CREDENTIALS)
                    .scope("report.write");                  // 사람이 없는 일
            var tv = RegisteredClient.withId("tv").clientId("ride-tv")
                    .clientSecret("{noop}" + TV)
                    .clientAuthenticationMethod(
                            ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                    .authorizationGrantType(AuthorizationGrantType.DEVICE_CODE)
                    .scope("rental.read");                   // 자판이 없는 기기
            return new InMemoryRegisteredClientRepository(
                    Issuer.mobile().build(), batch.build(), tv.build());
        }
        // #endregion
        @Bean @Order(-1) SecurityFilterChain errors(HttpSecurity http) throws Exception { return http.securityMatcher(q -> q.getDispatcherType() == jakarta.servlet.DispatcherType.ERROR).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
        // #region door
        /** 기기 흐름의 주소는 처음에 꺼져 있어서 켜 줘야 해요. */
        @Bean @Order(0) SecurityFilterChain device(HttpSecurity http)
                throws Exception {
            return http.oauth2AuthorizationServer(as -> {
                        http.securityMatcher(as.getEndpointsMatcher());
                        as.deviceAuthorizationEndpoint(d -> { });
                    })
                    // #endregion
                    .authorizeHttpRequests(a -> a.anyRequest().authenticated()).exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/login"), new MediaTypeRequestMatcher(MediaType.TEXT_HTML))).build();
        }
    }
    static final int[] W = {42, 6, 34};
    static void show(String what, Web.Reply r, String extra) { String e = field(r.body(), "error"); row(W, what, r.status(), e != null ? e : extra); }
    static String one(String html, String regex) { var m = Pattern.compile(regex).matcher(html); return m.find() ? m.group(1) : ""; }

    public static void main(String[] args) {
        try (var s = Web.start(App.class)) {
            var any = s.caller(); row(W, "사람이 없는 일(배치)", "답", "결과");
            var batch = any.post("/oauth2/token", Map.of("grant_type", "client_credentials", "scope", "report.write"), "Authorization", basic("ride-batch", BATCH)); String t = field(batch.body(), "access_token"); show("배치가 자기 이름으로 토큰을 받음", batch, "sub=" + field(payload(t), "sub")); row(W, "그 토큰으로 u1의 대여 보기", any.with(t).get("/api/tenants/A/rentals/R1").status(), "이 API가 받는 앱이 아님");

            say(""); row(W, "자판이 없는 TV", "답", "결과"); String tv = basic("ride-tv", TV);
            // #region device
            var begin = any.post("/oauth2/device_authorization",
                    Map.of("scope", "rental.read"), "Authorization", tv);
            String shown = field(begin.body(), "user_code");      // 화면에 보일 글자
            var poll = Map.of("grant_type",
                    "urn:ietf:params:oauth:grant-type:device_code",
                    "device_code", field(begin.body(), "device_code"));
            var wait = any.post("/oauth2/token", poll, "Authorization", tv);
            // #endregion
            show("TV가 코드를 받음", begin, "화면에 " + shown.length() + "글자를 보여 줌"); show("아직 아무도 허락하지 않았을 때", wait, "");
            var phone = s.caller(); PortalDoor.login(phone, "u1"); var ask = phone.get("/oauth2/device_verification?user_code=" + shown, "Accept", "text/html"); String state = one(ask.body(), "name=\"state\" value=\"([^\"]*)\"");
            var yes = phone.send("POST", "/oauth2/device_verification", "client_id=ride-tv&user_code=" + shown + "&state=" + Web.enc(state) + "&scope=rental.read", "Content-Type", "application/x-www-form-urlencoded", "Accept", "text/html"); row(W, "u1이 휴대전화에서 글자를 확인하고 허락", yes.status(), yes.goesTo());
            var got = any.post("/oauth2/token", poll, "Authorization", tv); show("TV가 다시 물어봄", got, got.status() == 200 ? "sub=" + field(payload(field(got.body(), "access_token")), "sub") : "");

            say(""); row(W, "옛 방식", "답", "인가 서버의 답"); show("비밀번호를 앱에 주고 토큰 받기(password)", any.post("/oauth2/token", Map.of("grant_type", "password", "username", "u1", "password", "x"), "Authorization", basic("ride-batch", BATCH)), "");
            var imp = new Trip(); imp.ask.put("response_type", "token"); var ir = imp.go(phone); row(W, "주소에 토큰을 실어 받기(implicit)", ir.status(), ir.query("error") != null ? ir.query("error") : ir.query("access_token") == null ? "토큰 없음" : "토큰!");
            // #region password
            var greedy = s.caller();                        // 앱이 비밀번호를 받아 둔 경우
            PortalDoor.login(greedy, "u1");                 // 사람인 척 로그인
            var open = greedy.get("/portal");
            // #endregion
            say(""); row(W, "앱이 u1의 비밀번호를 가지고 있으면", "답", ""); row(W, "포털에 u1로 로그인", open.status(), "범위도 한계도 없음");
        }
    }
}
