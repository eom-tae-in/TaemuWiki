package ch03;

import static kit.Kit.*;
import static ride.Ride.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import kit.Web;
import org.springframework.jdbc.core.JdbcTemplate;
import ride.PortalDoor;
import ride.Ride;
import ride.Store;

/** 로그인부터 반납 요청까지 한 걸음씩. 주고받은 값의 원문은 찍지 않아요. */
public class Journey {
    static final int[] W = {24, 18, 6};

    public static String random() { byte[] b = new byte[32]; new SecureRandom().nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    public static String s256(String v) {
        try { return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.US_ASCII))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    public static String field(String json, String name) {
        var m = java.util.regex.Pattern.compile("\"" + name + "\":\"([^\"]*)\"").matcher(json); return m.find() ? m.group(1) : null;
    }

    public static void main(String[] args) {
        try (var server = Web.start(Ride.class)) {
            var browser = server.caller(); var app = server.caller(); var db = server.get(JdbcTemplate.class);
            // #region trip
            String state = random(), verifier = random();
            String start = "/oauth2/authorize?" + Web.form(Map.of(
                    "response_type", "code", "client_id", CLIENT,
                    "redirect_uri", CALLBACK, "state", state,
                    "scope", "openid rental.read rental.return",
                    "code_challenge", s256(verifier), "code_challenge_method", "S256"));

            var first = browser.get(start, "Accept", "text/html"); // 아직 모르는 사람
            var login = PortalDoor.login(browser, "u1");   // 비밀번호는 인가 서버에만
            var back  = browser.get(start, "Accept", "text/html"); // 이제 코드를 줘요
            var token = app.post("/oauth2/token", Map.of(
                    "grant_type", "authorization_code", "code", back.query("code"),
                    "redirect_uri", CALLBACK, "client_id", CLIENT,
                    "code_verifier", verifier));

            var signed = app.with(field(token.body(), "access_token"));
            var read = signed.get("/api/tenants/A/rentals/R1");
            var done = signed.post("/api/tenants/A/rentals/R1/return-requests");
            // #endregion
            row(W, "누가 누구에게", "한 일", "답", "그때 새로 생긴 것");
            row(W, "브라우저 → 인가 서버", "로그인 시작", first.status(), first.goesTo() + "로 가라는 안내");
            row(W, "브라우저 → 인가 서버", "이름과 비밀번호", login.status(), "로그인한 세션");
            row(W, "브라우저 → 인가 서버", "같은 요청 다시", back.status(), "인가 코드, state " + (state.equals(back.query("state")) ? "일치" : "다름"));
            row(W, "앱 → 인가 서버", "코드와 verifier", token.status(), "액세스 토큰, ID 토큰");
            row(W, "앱 → 대여 API", "R1 보기", read.status(), "응답: " + field(read.body(), "bike"));
            row(W, "앱 → 대여 API", "R1 반납 요청", done.status(), "DB에 적힌 요청 " + Store.requested(db) + "건");
        }
    }
}
