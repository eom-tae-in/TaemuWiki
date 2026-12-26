package ch30;

import static kit.Kit.*;
import static ride.Trip.*;

import java.util.*;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import ride.*;

/** 웹 서버(기밀 클라이언트)의 로그인 처리에서 state, PKCE, nonce를 하나씩만 켜고 세 가지 공격을 해요. */
public class ThreeValues {
    static final String WEB = "ride-web", SECRET = random(), BACK = "https://web.example.test/login/callback";
    @kit.Boot @Import(Ride.class) static class App {
        @Bean @Primary RegisteredClientRepository known() {
            return new InMemoryRegisteredClientRepository(RegisteredClient.withId("web").clientId(WEB).clientSecret("{noop}" + SECRET).clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri(BACK).scope("openid").clientSettings(ClientSettings.builder().requireProofKey(false).requireAuthorizationConsent(false).build()).build());
        }
    }
    static Web.Server s;

    /** 우리 웹 서버의 로그인 처리. 브라우저 세션마다 하나씩 있어요. */
    // #region site
    static class Site {
        final Set<String> on; Trip mine; String user;   // 켠 확인, 진행 중인 로그인
        Site(Set<String> on) { this.on = on; }

        /** 로그인 단추를 누름. 세 값을 만들어 이 세션에 적어 둬요. */
        Trip start() {
            mine = new Trip(WEB, BACK, "openid");
            if (!on.contains("PKCE")) {
                mine.ask.remove("code_challenge");
                mine.ask.remove("code_challenge_method");
            }
            return mine;
        }

        /** 브라우저가 코드를 들고 돌아옴. */
        String callback(String code, String state) {
            if (on.contains("state")
                    && (mine == null || !mine.state.equals(state)))
                return "state에서 멈춤";
            var form = (mine == null ? new Trip(WEB, BACK, "openid") : mine)
                    .swap(code);
            if (!on.contains("PKCE")) form.remove("code_verifier");
            var got = s.caller().post("/oauth2/token", form,
                    "Authorization", basic(WEB, SECRET));
            if (got.status() != 200) return "PKCE에서 멈춤";
            return finish(field(got.body(), "id_token"));
        }

        /** ID 토큰으로 누구인지 정해요. 서명과 발급자는 확인했다고 봐요. */
        String finish(String idToken) {
            String said = field(payload(idToken), "nonce");
            if (on.contains("nonce")
                    && (mine == null || !mine.nonce.equals(said)))
                return "nonce에서 멈춤";
            mine = null;                                // 한 번 쓰면 버려요
            return user = field(payload(idToken), "sub");
        }
    }
    // #endregion

    static Web.Caller login(String who) { var b = s.caller(); PortalDoor.login(b, who); return b; }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            s = server; var u1 = login("u1"); var u2 = login("u2");
            var ways = new LinkedHashMap<String, Set<String>>(); ways.put("없음", Set.of()); ways.put("state만", Set.of("state")); ways.put("PKCE만", Set.of("PKCE")); ways.put("nonce만", Set.of("nonce")); ways.put("셋 다", Set.of("state", "PKCE", "nonce"));
            int[] w = {8, 11, 24, 26}; row(w, "켠 확인", "정상", "훔친 코드 끼우기", "남의 코드로 로그인시키기", "옛 ID 토큰 끼우기");
            for (var e : ways.entrySet()) {
                var on = e.getValue(); var normal = new Site(on); var t = normal.start(); String ok = normal.callback(t.go(u1).query("code"), t.state);
                // 훔친 코드 끼우기: u2(공격자)가 u1의 코드를 자기 로그인에 붙여 넣어요
                var victim = new Site(on); String stolen = victim.start().go(u1).query("code"); var thief = new Site(on); var tt = thief.start(); String inject = thief.callback(stolen, tt.state);
                // 남의 코드로 로그인시키기: u2의 코드가 든 주소를 u1의 브라우저가 열어요
                var lure = new Site(on); var lt = lure.start(); String bait = lt.go(u2).query("code"); var innocent = new Site(on); innocent.start(); String csrf = innocent.callback(bait, lt.state);
                // 옛 ID 토큰 끼우기: 브라우저로 ID 토큰을 받는 옛 방식이라면
                var old = new Site(Set.of()); var ot = old.start(); var got = s.caller().post("/oauth2/token", drop(ot, ot.go(u1).query("code")), "Authorization", basic(WEB, SECRET)); var later = new Site(on); later.start(); String replay = later.finish(field(got.body(), "id_token"));
                row(w, e.getKey(), who(ok, "u1"), bad(inject), bad(csrf), bad(replay));
            }
        }
    }
    static Map<String, String> drop(Trip t, String code) { var f = t.swap(code); f.remove("code_verifier"); return f; }
    static String who(String r, String want) { return r.equals(want) ? want + " 로그인" : r; }
    static String bad(String r) { return r.startsWith("u") ? r + "로 로그인됨" : r; }
}
