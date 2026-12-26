package ch32;

import static kit.Kit.*;

import java.time.Duration;
import java.util.List;
import kit.Web;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;
import ride.Outside;
import ride.PortalDoor;
import ride.Trip;

/** 휴대전화 앱이 보내 준 토큰으로 우리 서버가 로그인시켜요. 무엇을 받아야 할까요? */
public class WrongProof {
    static Web.Server provider;

    // #region ways
    /** 액세스 토큰을 받아 제공자에게 "누구 것인가요?"만 물어요. */
    static String byAccessToken(String access) {
        var who = provider.caller().with(access).get("/userinfo");
        return who.status() == 200
                ? Trip.field(who.body(), "sub") + "로 로그인" : "거절";
    }
    /** ID 토큰을 받아 "우리 앱에 준 것인가요?"까지 봐요. */
    static String byIdToken(String id) {
        try { return ours().decode(id).getSubject() + "로 로그인"; }
        catch (JwtValidationException e) { return "거절: 받을 앱이 다름"; }
        catch (JwtException e) { return "거절"; }
    }
    static JwtDecoder ours() {
        var d = NimbusJwtDecoder.withJwkSetUri(provider.url("/oauth2/jwks"))
                .build();
        d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(List.of(
                new JwtTimestampValidator(Duration.ofSeconds(60)),
                new JwtIssuerValidator(provider.url("")),
                new JwtClaimValidator<List<String>>("aud",
                        aud -> aud != null && aud.contains("our-app")))));
        return d;
    }
    // #endregion

    /** u1이 이 앱에서 스스로 로그인했어요. 앱이 받은 토큰 답을 돌려줘요. */
    static String login(String app, String secret) {
        var phone = provider.caller(); PortalDoor.login(phone, "u1"); var trip = new Trip(app, "https://" + app + ".example.test/back", "openid profile");
        var f = trip.swap(trip.go(phone).query("code")); f.remove("client_id"); return provider.caller().post("/oauth2/token", f, "Authorization", Trip.basic(app, secret)).body();
    }

    public static void main(String[] args) {
        try (var p = Web.start(Outside.class)) {
            provider = p; String a = Trip.random(), b = Trip.random();
            Outside.register(p, Outside.client("our-app", a, "https://our-app.example.test/back", false)); Outside.register(p, Outside.client("fun-game", b, "https://fun-game.example.test/back", false));
            String mine = login("our-app", a), game = login("fun-game", b); int[] w = {30, 24, 26};
            row(w, "우리 서버가 받는 것", "u1이 우리 앱에서", "게임 회사가 가져와서"); row(w, "액세스 토큰(누구인지만)", byAccessToken(Trip.field(mine, "access_token")), byAccessToken(Trip.field(game, "access_token")));
            row(w, "ID 토큰(받을 앱까지)", byIdToken(Trip.field(mine, "id_token")), byIdToken(Trip.field(game, "id_token")));
        }
    }
}
