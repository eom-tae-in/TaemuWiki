package ch41;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import com.nimbusds.jose.util.JSONObjectUtils;
import java.util.*;
import kit.Web;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.core.*;
import ride.*;

/** 안내장 읽기부터 API 부르기까지 한 번에 따라가요. 그다음 돌아올 주소를 조금씩 바꿔 봐요. */
public class FullTrip {
    static final int[] W = {24, 30, 24};

    /** JWT 한 칸의 이름들. */
    static String names(String jwt) { return String.join(", ", new TreeSet<>(json(payload(jwt)).keySet())); }
    static Map<String, Object> json(String s) { try { return JSONObjectUtils.parse(s); } catch (Exception e) { throw new IllegalStateException(e); } }

    public static void main(String[] args) {
        try (var server = Web.start(new Class<?>[]{Ride.class, ErrorDoor.class})) {
            var app = server.caller(); var browser = server.caller();

            // 1. 안내장
            var card = app.get("/.well-known/openid-configuration"); var paper = json(card.body());
            int[] v = {38, 40}; row(v, "안내장의 칸", "값");
            for (String k : List.of("issuer", "authorization_endpoint", "token_endpoint", "jwks_uri", "code_challenge_methods_supported")) row(v, k, String.valueOf(paper.get(k)).replace(ISSUER, k.equals("issuer") ? ISSUER : "…"));

            // 2~6. 한 번의 로그인
            say(""); row(W, "누가 어디로", "보낸 것", "받은 것");
            PortalDoor.login(browser, "u1"); var trip = new Trip();
            var back = trip.go(browser); String code = back.query("code");
            row(W, "브라우저 → 인가 서버", "앱, 범위, state, 도전값", back.status() + " 코드와 state");
            row(W, "앱 안에서", "돌아온 state", trip.state.equals(back.query("state")) ? "내가 보낸 것과 같음" : "다름");
            var got = app.post("/oauth2/token", trip.swap(code)); var bag = json(got.body());
            row(W, "앱 → 인가 서버", "코드, 원래 값", got.status() + " " + String.join(", ", new TreeSet<>(bag.keySet())).replace("access_token", "액세스 토큰").replace("id_token", "ID 토큰").replaceAll(", (expires_in|scope|token_type)", ""));
            String access = (String) bag.get("access_token"), id = (String) bag.get("id_token");
            var claims = json(payload(id));
            row(W, "앱 안에서", "ID 토큰의 nonce와 aud", trip.nonce.equals(claims.get("nonce")) && String.valueOf(claims.get("aud")).contains(CLIENT) ? "내 로그인, 내 앱" : "다름");
            row(W, "앱 → 대여 API", "액세스 토큰", app.with(access).get("/api/tenants/A/rentals/R1").status() + " B17");
            row(W, "앱 → 대여 API", "ID 토큰", app.with(id).get("/api/tenants/A/rentals/R1").status());
            say(""); row(new int[]{16, 60}, "토큰", "들어 있는 칸"); row(new int[]{16, 60}, "ID 토큰", names(id)); row(new int[]{16, 60}, "액세스 토큰", names(access));

            // 돌아올 주소
            var known = RegisteredClient.withId("two").clientId("desktop").clientAuthenticationMethod(ClientAuthenticationMethod.NONE).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri("http://127.0.0.1:8400/back").scope("openid").scope(READ).clientSettings(ClientSettings.builder().requireProofKey(true).build()).build();
            server.get(InMemoryRegisteredClientRepository.class).save(known);
            int[] r = {44, 10, 16}; say(""); row(r, "등록한 주소: https://client.example.test/callback", "", ""); row(r, "인가 요청에 적은 주소", "답", "브라우저가 간 곳");
            for (String to : List.of(CALLBACK, CALLBACK + "/", CALLBACK + "?next=home", CALLBACK.replace("callback", "Callback"), CALLBACK.replace("https", "http"), CALLBACK.replace("client.", "evil."), CALLBACK + "#x")) ask(r, browser, CLIENT, to);
            say(""); row(r, "등록한 주소: http://127.0.0.1:8400/back", "", ""); row(r, "인가 요청에 적은 주소", "답", "브라우저가 간 곳");
            for (String to : List.of("http://127.0.0.1:8400/back", "http://127.0.0.1:51234/back", "http://127.0.0.1:51234/other", "http://localhost:8400/back")) ask(r, browser, "desktop", to);

            var t = new Trip(); var f = t.swap(t.go(browser).query("code")); f.put("redirect_uri", CALLBACK + "/"); var no = app.post("/oauth2/token", f);
            say(""); row(r, "코드를 바꿀 때만 다른 주소를 적으면", no.status() + " " + field(no.body(), "error"));
        }
    }
    static void ask(int[] r, Web.Caller browser, String client, String to) {
        var t = new Trip(client, to, "openid " + READ); var a = t.go(browser); String went = a.header("Location");
        row(r, to.replace("https://client.example.test", "https://client…"), a.status(), went.isEmpty() ? "안 감" : a.query("code") != null ? "앱으로, 코드와" : "앱으로, " + a.query("error"));
    }
}
