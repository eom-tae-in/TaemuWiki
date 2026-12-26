package ch28;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import ride.*;

/** 허락 화면이 있는 인가 서버. u1이 "보기"만 맡기면 앱은 무엇까지 할 수 있나요? */
public class FourRoles {
    @kit.Boot @Import(Ride.class) static class App {
        // #region client
        @Bean @Primary RegisteredClientRepository asking() {
            return new InMemoryRegisteredClientRepository(Issuer.mobile()
                    .clientSettings(ClientSettings.builder()
                            .requireProofKey(true)
                            .requireAuthorizationConsent(true)      // 물어보기
                            .build()).build());
        }
        // #endregion
    }

    /** 허락 화면에서 고른 것만 체크해 보내요. */
    static Web.Reply agree(Web.Caller browser, Web.Reply page, List<String> picked) {
        String state = find(page.body(), "name=\"state\" value=\"([^\"]*)\"");
        return browser.send("POST", "/oauth2/authorize", "client_id=" + CLIENT + "&state=" + Web.enc(state) + picked.stream().map(s -> "&scope=" + s).collect(Collectors.joining()), "Content-Type", "application/x-www-form-urlencoded", "Accept", "text/html");
    }
    static String find(String html, String regex) { var m = Pattern.compile(regex).matcher(html); return m.find() ? m.group(1) : ""; }
    static String asked(String html) { var m = Pattern.compile("type=\"checkbox\"[^>]*value=\"([^\"]*)\"").matcher(html); return m.results().map(r -> r.group(1)).distinct().collect(Collectors.joining(", ")); }

    public static void main(String[] args) {
        try (var s = Web.start(App.class)) {
            var browser = s.caller(); var app = s.caller(); var db = s.get(JdbcTemplate.class); PortalDoor.login(browser, "u1"); int[] w = {34, 24}; int[] v = {34, 14, 14};
            row(w, "u1이 앱에서 로그인을 눌러요", "일어난 일");
            var trip = new Trip(); var page = trip.go(browser); row(w, "허락 화면이 물어본 것", asked(page.body()));
            var back = agree(browser, page, List.of(READ)); var token = app.post("/oauth2/token", trip.swap(back.query("code"))); String access = field(token.body(), "access_token"); row(w, "u1이 고른 것", READ); row(w, "토큰에 적힌 범위", field(token.body(), "scope")); row(w, "토큰의 주인(sub)", field(payload(access), "sub")); row(w, "토큰을 받은 앱(client_id)", field(payload(access), "client_id"));
            var api = app.with(access); say(""); row(v, "앱이 u1의 토큰으로", "답", "반납 요청"); String r1 = "/api/tenants/A/rentals/R1"; row(v, "R1 보기", api.get(r1).status(), Store.requested(db) + "건"); row(v, "R1 반납", api.post(r1 + "/return-requests").status(), Store.requested(db) + "건"); row(v, "남의 R2 보기", api.get("/api/tenants/A/rentals/R2").status(), Store.requested(db) + "건");
            say(""); row(w, "다음에 다시 오면", "일어난 일");
            var again = new Trip(CLIENT, CALLBACK, "openid " + READ); var b2 = again.go(browser); row(w, "보기만 달라고 함", b2.query("code") != null ? "안 묻고 바로 코드" : "다시 물음");
            var more = new Trip(); var p3 = more.go(browser); row(w, "반납까지 달라고 함", p3.query("code") != null ? "안 묻고 바로 코드" : "다시 물음: " + asked(p3.body().replaceAll("(?s)already.*", "")));
            var u2 = s.caller(); PortalDoor.login(u2, "u2"); var no = agree(u2, new Trip().go(u2), List.of()); row(w, "u2가 처음 와서 취소", "코드 " + (no.query("code") == null ? "없음" : "있음") + ", error=" + no.query("error"));
        }
    }
}
