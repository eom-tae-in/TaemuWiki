package cards;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import kit.Web;
import ride.*;

/** 과제 E01, E03, E04, E05. 이 책의 인가 서버에서 코드 흐름을 바꿔 가며 봐요. */
public class Oidc {
    static final int[] W = {44, 6, 28};
    static void show(String what, Web.Reply r) { String e = field(r.body(), "error"); if (e == null) e = r.query("error"); row(W, what, r.status(), e != null ? e : r.status() == 200 ? "토큰을 받음" : r.query("code") != null ? "코드를 받음" : ""); }

    public static void main(String[] args) {
        try (var s = Web.start(Ride.class)) {
            var app = s.caller(); var browser = s.caller();
            switch (args[0]) {
                case "E01" -> {
                    String m = app.get("/.well-known/openid-configuration").body(); int[] w = {28, 44, 8}; row(w, "안내서의 칸", "값", "설정과");
                    String[][] want = {{"issuer", ISSUER}, {"authorization_endpoint", ISSUER + "/oauth2/authorize"}, {"token_endpoint", ISSUER + "/oauth2/token"}, {"jwks_uri", ISSUER + "/oauth2/jwks"}};
                    for (var x : want) row(w, x[0], field(m, x[0]), x[1].equals(field(m, x[0])) ? "같음" : "다름");
                }
                case "E03" -> {
                    PortalDoor.login(browser, "u1"); row(W, "공개 클라이언트가 코드를 달라고 함", "답", "결과");
                    var ok = new Trip(); var back = ok.go(browser); show("challenge를 넣음(S256)", back); show("  그 코드와 verifier로 교환", app.post("/oauth2/token", ok.swap(back.query("code"))));
                    var none = new Trip(); none.ask.remove("code_challenge"); none.ask.remove("code_challenge_method"); show("challenge를 빼먹음", none.go(browser));
                    var plain = new Trip(); plain.ask.put("code_challenge", plain.verifier); plain.ask.put("code_challenge_method", "plain"); show("plain으로 보냄", plain.go(browser));
                    var late = new Trip(); var f = late.swap(late.go(browser).query("code")); f.remove("code_verifier"); row(W, "verifier 없이 교환", app.post("/oauth2/token", f, "Accept", "application/json").status(), "앱을 알아보지 못함");
                }
                case "E04", "E05" -> {
                    PortalDoor.login(browser, "u1"); var trip = new Trip(); String got = app.post("/oauth2/token", trip.swap(trip.go(browser).query("code"))).body(); String id = field(got, "id_token"), access = field(got, "access_token"), r1 = "/api/tenants/A/rentals/R1"; int[] w = {40, 34, 34};
                    if (args[0].equals("E04")) {
                        row(w, "", "ID 토큰", "액세스 토큰"); row(w, "누구에게 보여 주나(aud)", payload(id).replaceAll(".*\"aud\":\\[?\"([^\"]*)\".*", "$1"), payload(access).replaceAll(".*\"aud\":\\[?\"([^\"]*)\".*", "$1"));
                        row(w, "nonce", field(payload(id), "nonce") != null ? trip.nonce.equals(field(payload(id), "nonce")) ? "보낸 것과 같음" : "다름" : "없음", field(payload(access), "nonce") != null ? "있음" : "없음"); row(w, "대여 API에 내면", app.with(id).get(r1).status(), app.with(access).get(r1).status());
                    } else {
                        int[] v = {40, 12, 14}; row(v, "", "포털 화면", "토큰으로 API"); row(v, "로그아웃하기 전", browser.get("/portal").status(), app.with(access).get(r1).status());
                        browser.post("/logout", java.util.Map.of("_csrf", PortalDoor.csrf(browser))); row(v, "포털에서 로그아웃한 뒤", browser.get("/portal").status(), app.with(access).get(r1).status());
                    }
                }
                default -> throw new IllegalArgumentException(args[0]);
            }
        }
    }
}
