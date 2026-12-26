package ch40;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import com.nimbusds.jose.jwk.RSAKey;
import java.time.Duration;
import java.util.*;
import javax.sql.DataSource;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.*;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.security.oauth2.server.authorization.token.*;
import ride.*;

/** 인가 서버를 껐다 켜고, 무엇이 남았는지 봐요. 메모리에 둘 때와 DB에 둘 때를 견줘요. */
public class Restart {
    /** 인가 서버 밖에서 계속 사는 것들: DB와 키 보관소. */
    static final DataSource OUT = new DriverManagerDataSource("jdbc:h2:mem:ch40;DB_CLOSE_DELAY=-1");
    static final RSAKey KEPT = Keys.newKey();
    static final String SECRET = random();

    @Boot @Import({Issuer.class, PortalDoor.class, Keys.class}) static class Memory {
        @Bean DataSource none() { return OUT; }
        @Bean OAuth2AuthorizationService authorizations() { return new InMemoryOAuth2AuthorizationService(); }
    }
    @Boot @Import({Issuer.class, PortalDoor.class, Keys.class}) static class Database {
        @Bean DataSource outside() { return OUT; }
        // #region stores
        @Bean @Primary RegisteredClientRepository apps(DataSource db) {
            return new JdbcRegisteredClientRepository(new JdbcTemplate(db));
        }
        @Bean OAuth2AuthorizationService authorizations(DataSource db,
                RegisteredClientRepository apps) {
            return new JdbcOAuth2AuthorizationService(new JdbcTemplate(db), apps);
        }
        @Bean @Primary RSAKey keptKey() { return KEPT; }   // 키 보관소에서 읽었다고 쳐요
        // #endregion
        // #region plain
        /** DB에서 되읽을 때 스프링이 믿는 목록 종류로 담아요. List.of면 500이에요. */
        @Bean @Primary OAuth2TokenCustomizer<JwtEncodingContext> plainList() {
            return c -> {
                if (!OAuth2TokenType.ACCESS_TOKEN.equals(c.getTokenType())) return;
                c.getJwsHeader().type("at+jwt");
                c.getClaims().audience(new ArrayList<>(List.of(API)));
            };
        }
        // #endregion
    }

    static RegisteredClient partner(Duration access, Duration refresh) {
        return RegisteredClient.withId("p1").clientId("partner-web").clientSecret("{noop}" + SECRET)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC).authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE).authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri(CALLBACK).scope("openid").scope(READ).clientSettings(ClientSettings.builder().requireProofKey(true).build())
                .tokenSettings(TokenSettings.builder().accessTokenTimeToLive(access).refreshTokenTimeToLive(refresh).build()).build();
    }
    record Got(String access, String refresh) { }
    static Got login(Web.Server auth, Web.Caller browser) {
        var t = new Trip("partner-web", CALLBACK, "openid " + READ); var form = t.swap(t.go(browser).query("code")); form.remove("client_id");
        var r = auth.caller().post("/oauth2/token", form, "Authorization", basic("partner-web", SECRET)); return new Got(field(r.body(), "access_token"), field(r.body(), "refresh_token"));
    }
    static String renew(Web.Server auth, String refresh) {
        var r = auth.caller().post("/oauth2/token", Map.of("grant_type", "refresh_token", "refresh_token", refresh), "Authorization", basic("partner-web", SECRET));
        return r.status() == 200 ? "됨" : r.status() + " " + field(r.body(), "error");
    }
    static String known(Web.Server auth) { return auth.get(RegisteredClientRepository.class).findByClientId("partner-web") == null ? "모름" : "알아봄"; }
    /** API가 공개키 목록을 새로 받아 옛 토큰을 확인해요. */
    static String check(Web.Server auth, String access) { var api = NimbusJwtDecoder.withJwkSetUri(auth.url("/oauth2/jwks")).validateType(false).build(); api.setJwtValidator(new JwtTimestampValidator()); try { api.decode(access); return "받음"; } catch (JwtException e) { return "거절"; } }
    static String session(Web.Server auth, Map<String, String> cookies) { var b = auth.caller(); b.cookies.putAll(cookies); return b.get("/portal").status() == 200 ? "그대로" : "다시 로그인"; }

    static String[] round(Class<?> config) {
        Got got; Map<String, String> cookies;
        try (var auth = Web.start(config, "spring.main.allow-bean-definition-overriding=true")) {
            var apps = auth.get(RegisteredClientRepository.class); if (apps.findByClientId("partner-web") == null) apps.save(partner(Duration.ofMinutes(5), Duration.ofDays(30)));
            var b = auth.caller(); PortalDoor.login(b, "u1"); got = login(auth, b); cookies = Map.copyOf(b.cookies);
        }
        try (var auth = Web.start(config, "spring.main.allow-bean-definition-overriding=true")) { return new String[]{known(auth), check(auth, got.access()), renew(auth, got.refresh()), session(auth, cookies)}; }
    }

    public static void main(String[] args) {
        String at = "org/springframework/security/oauth2/server/authorization/";
        new ResourceDatabasePopulator(new ClassPathResource(at + "client/oauth2-registered-client-schema.sql"), new ClassPathResource(at + "oauth2-authorization-schema.sql")).execute(OUT);
        int[] w = {34, 24, 18}; String[] m = round(Memory.class), d = round(Database.class);
        row(w, "인가 서버를 껐다 켜면", "메모리에 뒀을 때", "DB와 키 보관소"); String[] what = {"등록해 둔 협력사 앱", "이미 나간 액세스 토큰", "갱신 토큰", "브라우저의 로그인"};
        for (int i = 0; i < 4; i++) row(w, what[i], m[i], d[i]);

        var db = new JdbcTemplate(OUT); db.update("DELETE FROM oauth2_authorization"); db.update("DELETE FROM oauth2_registered_client");
        try (var auth = Web.start(Database.class, "spring.main.allow-bean-definition-overriding=true")) {
            auth.get(RegisteredClientRepository.class).save(partner(Duration.ofSeconds(1), Duration.ofSeconds(2)));
            var b = auth.caller(); PortalDoor.login(b, "u1"); Got got = login(auth, b);
            String secret = db.queryForObject("SELECT client_secret FROM oauth2_registered_client", String.class);
            String kept = new String(db.queryForObject("SELECT refresh_token_value FROM oauth2_authorization", byte[].class));
            int[] v = {34, 24}; say(""); row(v, "DB에 적힌 것", "모양"); row(v, "앱의 비밀값", secret.startsWith("{bcrypt}") ? "해시" : "원문"); row(v, "갱신 토큰", kept.equals(got.refresh()) ? "원문 그대로" : "다른 모양");
            for (int i = 0; i < 4; i++) login(auth, b); nap(2300);
            say(""); row(v, "로그인 다섯 번, 모두 끝난 뒤", ""); row(v, "갱신 토큰", renew(auth, got.refresh())); row(v, "표에 남은 줄", db.queryForObject("SELECT COUNT(*) FROM oauth2_authorization", Integer.class) + "줄");
            // #region sweep
            // 갱신 토큰이 끝난 줄을 지워요. 진짜라면 정해 둔 시각마다 나눠서 해요.
            int gone = db.update("""
                    DELETE FROM oauth2_authorization
                     WHERE COALESCE(refresh_token_expires_at, access_token_expires_at,
                                    authorization_code_expires_at) < ?
                    """, java.sql.Timestamp.from(java.time.Instant.now()));
            // #endregion
            row(v, "우리가 치운 줄", gone + "줄");
        }
    }
}
