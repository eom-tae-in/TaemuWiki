package ch32;

import static kit.Kit.*;

import java.util.Map;
import kit.Boot;
import kit.Web;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.Outside;
import ride.PortalDoor;
import ride.Trip;

/** 다른 서버의 로그인을 빌려 쓰는 도서관 웹. 제공자(ride.Outside)와는 주소로만 이어져 있어요. */
public class OidcClient {
    static final String SECRET = Trip.random();

    @Boot @Import(Pages.class)
    static class Library {
        // #region client
        @Bean ClientRegistrationRepository providers(
                @Value("${provider}") String issuer) {
            return new InMemoryClientRegistrationRepository(
                    ClientRegistrations.fromIssuerLocation(issuer)   // 안내서를 읽어요
                            .registrationId("campus")
                            .clientId("library").clientSecret(SECRET)
                            .scope("openid", "profile")
                            .build());
        }
        @Bean SecurityFilterChain login(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
                    .oauth2Login(o -> o.failureHandler((req, res, e) -> {
                        res.setStatus(401);                          // 로그인 안 됨
                        res.getWriter().print(code(e));
                    }))
                    .build();
        }
        // #endregion
        static String code(Exception e) { return e instanceof OAuth2AuthenticationException o ? o.getError().getErrorCode() : e.getClass().getSimpleName(); }
    }
    @RestController static class Pages {
        // #region who
        @GetMapping("/me")
        Map<String, String> me(@AuthenticationPrincipal OidcUser who) {
            return Map.of("iss", who.getIssuer().toString(),
                    "sub", who.getSubject(),
                    "auth_time", who.getAuthenticatedAt() == null ? "없음" : "있음");
        }
        // #endregion
    }

    /** 브라우저 하나. 도서관과 제공자의 쿠키 통이 따로예요. */
    record Browser(Web.Caller library, Web.Caller provider) {
        static Browser open(Web.Server l, Web.Server p) { return new Browser(l.caller(), p.caller()); }
        /** 도서관의 "대학 로그인"을 누르고 제공자까지 가요. */
        String leave() { return library.get("/oauth2/authorization/campus").header("Location"); }
        /** 제공자에서 허락까지 하고, 도서관으로 돌아갈 주소를 받아요. */
        String back(String there, boolean agree) {
            var r = provider.get(Outside.path(there), "Accept", "text/html");
            if (r.status() == 200) {                             // 허락 화면
                var f = new java.util.LinkedHashMap<String, String>(); f.put("client_id", "library"); f.put("state", r.body().replaceAll("(?s).*name=\"state\" value=\"([^\"]*)\".*", "$1")); if (agree) f.put("scope", "profile");
                r = provider.post("/oauth2/authorize", f, "Accept", "text/html");
            }
            return Outside.path(r.header("Location"));
        }
        Web.Reply arrive(String back) { return library.get(back, "Accept", "text/html"); }
        String see(Web.Reply r) { return r.status() == 302 && library.get("/me").status() == 200 ? "로그인됨" : r.status() + " " + r.body(); }
    }

    public static void main(String[] args) {
        try (var provider = Web.start(Outside.class); var library = Web.start(Library.class, "provider=http://127.0.0.1:" + provider.port())) {
            Outside.register(provider, Outside.client("library", SECRET, library.url("/login/oauth2/code/campus"), true));
            var b = Browser.open(library, provider); PortalDoor.login(b.provider, "u1");

            String there = b.leave(); int[] w = {26, 40};
            row(w, "제공자로 보낸 칸", "값");
            for (String n : new String[]{"response_type", "scope", "code_challenge_method"}) row(w, n, Web.query(there, n));
            for (String n : new String[]{"state", "nonce", "code_challenge"}) row(w, n, Web.query(there, n) == null ? "없음" : "무작위 " + Web.query(there, n).length() + "글자");
            String before = b.library.cookies.get("JSESSIONID"); var in = b.arrive(b.back(there, true));
            String me = b.library.get("/me").body();
            say(""); row(w, "돌아온 뒤", "도서관이 아는 것"); row(w, "iss", Trip.field(me, "iss").equals(provider.url("")) ? "안내서의 발급자와 같음" : "다름"); row(w, "sub", Trip.field(me, "sub")); row(w, "auth_time", Trip.field(me, "auth_time")); row(w, "세션 번호", b.library.cookies.get("JSESSIONID").equals(before) ? "그대로" : "바뀜");

            int[] t = {36, 40}; say(""); row(t, "제공자가 비튼 것", "도서관의 답");
            String[][] bends = {{"", "비틀지 않음"}, {"iss", "ID 토큰의 발급자"}, {"aud", "ID 토큰을 받을 앱"}, {"exp", "끝난 ID 토큰"}, {"nonce", "다른 로그인의 nonce"}, {"key", "다른 키로 서명(번호는 같음)"}, {"userinfo", "UserInfo의 sub"}};
            for (var x : bends) { var one = Browser.open(library, provider); PortalDoor.login(one.provider, "u1"); String go = one.leave(); Outside.bend = x[0]; row(t, x[1], one.see(one.arrive(one.back(go, true)))); Outside.bend = ""; }

            say(""); row(t, "돌아오는 길에서", "도서관의 답");
            var no = Browser.open(library, provider); PortalDoor.login(no.provider, "u2"); row(t, "허락 화면에서 취소", no.see(no.arrive(no.back(no.leave(), false))));
            var a = Browser.open(library, provider); PortalDoor.login(a.provider, "u1"); String mine = a.back(a.leave(), true); var victim = Browser.open(library, provider); victim.leave(); row(t, "남이 시작한 주소를 연 브라우저", victim.see(victim.arrive(mine)));
            var twice = Browser.open(library, provider); PortalDoor.login(twice.provider, "u1"); String url = twice.back(twice.leave(), true); twice.arrive(url); var again = twice.arrive(url); row(t, "같은 주소를 한 번 더", again.status() + " " + again.body());
            var slow = Browser.open(library, provider); PortalDoor.login(slow.provider, "u1"); String late = slow.back(slow.leave(), true); slow.library.cookies.clear(); row(t, "도서관의 세션이 끝난 뒤", slow.see(slow.arrive(late)));
        }
    }
}
