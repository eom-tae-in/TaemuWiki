package ch38;

import static kit.Kit.*;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.*;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.*;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.DispatcherType;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.Keys;

/** 서명 키를 바꾸는 동안 API가 무엇을 받는지 봐요. 키는 켤 때마다 새로 만들어요. */
public class Rotation {
    /** 인가 서버가 내거는 공개키 목록. 실험이 여기에 넣고 빼요. */
    static final List<JWK> SHOWN = new ArrayList<>(); static final AtomicInteger ASKED = new AtomicInteger(); static HttpServer board; static int port;
    static void open() throws Exception {
        board = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0); port = board.getAddress().getPort();
        board.createContext("/jwks", x -> { ASKED.incrementAndGet(); byte[] b = new JWKSet(SHOWN).toString(true).getBytes(); x.getResponseHeaders().add("Content-Type", "application/json"); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); }); board.start();
    }
    static void show(RSAKey... keys) { SHOWN.clear(); for (var k : keys) SHOWN.add(k.toPublicJWK()); }

    static JwtDecoder decoder;
    @Boot @Import(Pages.class) static class Api {
        /** 오류 화면으로 넘어갈 때는 다시 묻지 않아요. 그래야 500이 500으로 보여요. */
        @Bean @Order(0) SecurityFilterChain errors(HttpSecurity http) throws Exception { return http.securityMatcher(q -> q.getDispatcherType() == DispatcherType.ERROR).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
        @Bean SecurityFilterChain api(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(j -> j.decoder(t -> decoder.decode(t)))).build(); }
    }
    @RestController static class Pages { @GetMapping("/r1") String r1() { return "R1"; } }

    // #region remember
    /** 키 목록을 기억하는 시간을 우리가 정한 확인. 처음 값은 5분이에요. */
    static JwtDecoder remember(long ms, boolean calm, boolean patient)
            throws Exception {
        var url = URI.create("http://127.0.0.1:" + port + "/jwks").toURL();
        var keys = JWKSourceBuilder.<SecurityContext>create(url)
                .refreshAheadCache(false)
                .cache(ms, 500);                    // 기억하는 시간
        if (calm) keys.rateLimited(30_000);         // 30초에 두 번까지만
        else keys.rateLimited(false);
        if (patient) keys.outageTolerant(60_000);   // 멈추면 옛 목록으로 1분
        return NimbusJwtDecoder.withJwkSource(keys.build()).build();
    }
    // #endregion

    static String sign(RSAKey key, String kid, JWK inside) throws Exception {
        var h = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(kid).type(JOSEObjectType.JWT); if (inside != null) h.jwk(inside.toPublicJWK());
        var t = new SignedJWT(h.build(), new JWTClaimsSet.Builder().subject("u1").expirationTime(new Date(System.currentTimeMillis() + 600_000)).build()); t.sign(new RSASSASigner(key)); return t.serialize();
    }
    static String sign(RSAKey key) throws Exception { return sign(key, key.getKeyID(), null); }
    static Web.Server api; static int[] W = {42, 14, 14};
    static Object hit(String token) { return api.caller().with(token).get("/r1").status(); }

    public static void main(String[] args) throws Exception {
        open(); RSAKey old = Keys.newKey(), next = Keys.newKey(), thief = Keys.newKey(); String a = sign(old), b = sign(next);
        try (var s = Web.start(Api.class)) {
            api = s; show(old); decoder = remember(1000, false, false);
            row(W, "키를 바꾸는 차례", "옛 키로 서명", "새 키로 서명");
            row(W, "목록에 옛 키만", hit(a), hit(b)); show(old, next); row(W, "새 키를 목록에 더함", hit(a), hit(b)); show(next); row(W, "옛 키를 목록에서 뺀 직후", hit(a), hit(b)); nap(1100); row(W, "기억이 끝난 뒤", hit(a), hit(b));

            say(""); row(W, "키 목록 서버가 멈추면", "기본", "옛 목록으로 버팀"); show(old); var plain = remember(1000, false, false); var patient = remember(1000, false, true); decoder = plain; hit(a); decoder = patient; hit(a); board.stop(0);
            decoder = plain; Object p1 = hit(a); decoder = patient; row(W, "기억하는 동안", p1, hit(a)); nap(1100); decoder = plain; p1 = hit(a); decoder = patient; row(W, "기억이 끝난 뒤", p1, hit(a)); open();

            say(""); show(old); int[] v = {42, 14, 14}; row(v, "토큰 50개를 보내면", "답", "키 목록 요청"); String url = "http://127.0.0.1:" + port + "/jwks";
            decoder = NimbusJwtDecoder.withJwkSetUri(url).build(); count(v, "아는 이름", old, false); count(v, "모르는 이름(스프링의 처음 값)", thief, true); decoder = remember(300_000, true, false); hit(a); count(v, "모르는 이름(30초에 두 번까지)", thief, true);

            say(""); int[] z = {42, 14}; row(z, "도둑이 만든 토큰", "답"); decoder = NimbusJwtDecoder.withJwkSetUri(url).build(); hit(a); row(z, "우리 키의 이름을 적고 자기 키로 서명", hit(sign(thief, old.getKeyID(), null))); row(z, "토큰 안에 자기 공개키를 넣음(jwk)", hit(sign(thief, thief.getKeyID(), thief)));
            show(next); row(z, "샌 옛 키로 서명, 목록에서 막 뺌", hit(a)); decoder = NimbusJwtDecoder.withJwkSetUri(url).build(); row(z, "  API의 기억까지 지움", hit(a));
        } finally { board.stop(0); }
    }
    static void count(int[] v, String what, RSAKey key, boolean fresh) throws Exception { ASKED.set(0); Object last = ""; for (int i = 0; i < 50; i++) last = hit(sign(key, fresh ? UUID.randomUUID().toString() : key.getKeyID(), null)); row(v, what, last, ASKED.get() + "번"); }
}
