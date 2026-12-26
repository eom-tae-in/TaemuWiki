package ch45;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import ride.*;

/** 스프링 인가 서버의 갱신을 처음 값과 바꿔 주기로 돌려 봐요. 옛 것이 다시 오면 무엇을 하는지도요. */
public class RealRefresh {
    static final String ONE = random(), TWO = random();
    @Boot @Import({Issuer.class, PortalDoor.class, Keys.class, ErrorDoor.class}) static class Auth {
        // #region setting
        @Bean @Primary RegisteredClientRepository apps() {
            var same = TokenSettings.builder().build();          // 처음 값
            var rotate = TokenSettings.builder().reuseRefreshTokens(false)
                    .refreshTokenTimeToLive(Duration.ofDays(14)).build();
            return new InMemoryRegisteredClientRepository(
                    app("same", ONE, same), app("rotate", TWO, rotate));
        }
        // #endregion
    }
    static RegisteredClient app(String id, String secret, TokenSettings t) {
        return RegisteredClient.withId(id).clientId(id).clientSecret("{noop}" + secret).clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE).authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri(CALLBACK).scope("openid").scope(READ).clientSettings(ClientSettings.builder().requireProofKey(true).build()).tokenSettings(t).build();
    }
    static Web.Server auth;
    static String login(String id, String secret) { var b = auth.caller(); PortalDoor.login(b, "u1"); var t = new Trip(id, CALLBACK, "openid " + READ); var f = t.swap(t.go(b).query("code")); f.remove("client_id"); return field(auth.caller().post("/oauth2/token", f, "Authorization", basic(id, secret)).body(), "refresh_token"); }
    static Web.Reply renew(String id, String secret, String refresh) { return auth.caller().post("/oauth2/token", Map.of("grant_type", "refresh_token", "refresh_token", refresh), "Authorization", basic(id, secret)); }

    static Object[] walk(String id, String secret) {
        String first = login(id, secret); var a = renew(id, secret, first); String second = field(a.body(), "refresh_token");
        var stolen = renew(id, secret, first); String after = stolen.status() == 200 ? field(stolen.body(), "refresh_token") : second;
        return new Object[]{first.equals(second) ? "같음" : "새것", stolen.status() == 200 ? "200" : stolen.status() + " " + field(stolen.body(), "error"), renew(id, secret, after).status()};
    }
    /** 같은 갱신 토큰을 두 화면이 함께 내요. 둘 다 받은 때와, 받은 것이 안 되는 때를 세요. */
    static int[] together(String id, String secret, int times) throws Exception {
        int both = 0, dead = 0; var pool = Executors.newFixedThreadPool(2);
        for (int i = 0; i < times; i++) {
            String r = login(id, secret); var gate = new CyclicBarrier(2); Callable<Web.Reply> one = () -> { gate.await(); return renew(id, secret, r); };
            var x = pool.submit(one); var y = pool.submit(one); var got = List.of(x.get(), y.get());
            if (got.stream().allMatch(g -> g.status() == 200)) { both++; for (var g : got) if (renew(id, secret, field(g.body(), "refresh_token")).status() != 200) { dead++; break; } }
        }
        pool.shutdown(); return new int[]{both, dead};
    }
    public static void main(String[] args) throws Exception {
        try (var a = Web.start(Auth.class, "spring.main.allow-bean-definition-overriding=true")) {
            auth = a; int[] w = {30, 24, 24}; Object[] s = walk("same", ONE), r = walk("rotate", TWO);
            row(w, "스프링 인가 서버", "처음 값", "바꿔 주기"); String[] what = {"갱신하면 갱신 토큰은", "옛 갱신 토큰을 다시 내면", "그 뒤 정상 앱의 갱신"}; for (int i = 0; i < 3; i++) row(w, what[i], s[i], r[i]);
            int n = 30; int[] t = together("rotate", TWO, n); say(""); int[] v = {44, 10}; row(v, "바꿔 주기에서, 두 화면이 함께 갱신(" + n + "번)", ""); row(v, "둘 다 새 토큰을 받음", t[0] + "번"); row(v, "그 가운데 한쪽 토큰이 이미 못 쓰는 것", t[1] + "번");
        }
    }
}
