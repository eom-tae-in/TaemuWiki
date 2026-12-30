import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.math.BigInteger;
import java.time.Instant;
import java.util.*;

/** 안쪽 토큰 서버의 흉내. 문(nginx)이 물으면 바깥 토큰을 확인하고, 서비스가 부탁하면 다음 서비스용 토큰으로 바꿔 줘요. */
class Inner {
    static final KeyPair mine = keys();
    static final String KID = "inner-" + Instant.now().getEpochSecond();    // 키가 바뀌면 이름도 바꿔요. 같으면 서비스가 옛 키로 확인해 401
    static final int SECONDS = 120;                                        // 안쪽 토큰의 수명
    static final Map<String, String> SECRETS = Map.of("bikes", "bikes-secret", "stock", "stock-secret");
    static final Map<String, Set<String>> MAY_CALL = Map.of("bikes", Set.of("stock"));   // 누가 누구를 부를 수 있나
    static int asked = 0, exchanged = 0;

    public static void main(String[] a) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress(9100), 0);
        s.createContext("/check", x -> safe(x, Inner::check));             // 문이 요청마다 물어요
        s.createContext("/token", x -> safe(x, Inner::exchange));          // RFC 8693 토큰 교환
        s.createContext("/jwks.json", x -> reply(x, 200, jwks()));
        s.createContext("/count", x -> reply(x, 200, "문이 " + asked + "번 물었고, 토큰을 " + exchanged + "번 바꿨어요\n"));
        s.start();
    }

    /** 바깥 토큰을 확인하고, 바로 뒤의 서비스(bikes)만 받는 안쪽 토큰을 헤더에 담아요. */
    static void check(HttpExchange x) throws Exception {
        asked++;
        String h = x.getRequestHeaders().getFirst("Authorization");
        if (h == null || !h.startsWith("Bearer ")) { deny(x, "토큰이 없음"); return; }
        String r = Jwt.check(h.substring(7), "RS256", outer(), "https://auth.example.com", "https://api.example.com", Instant.now());
        if (!r.startsWith("통과: ")) { deny(x, r); return; }
        String user = r.substring(4);
        x.getResponseHeaders().set("X-User", user);
        x.getResponseHeaders().set("X-Inner-Token", token(user, "bikes", null, ""));
        x.sendResponseHeaders(204, -1); x.close();
    }

    /** subject_token(누구를 위해)과 부른 앱의 비밀번호(누가)를 보고, audience만 받는 새 토큰을 줘요. */
    static void exchange(HttpExchange x) throws Exception {
        Map<String, String> q = form(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        String[] who = basic(x.getRequestHeaders().getFirst("Authorization"));
        if (who == null || !who[1].equals(SECRETS.get(who[0]))) { reply(x, 401, "{\"error\":\"invalid_client\"}\n"); return; }
        String r = Jwt.check(q.getOrDefault("subject_token", ".."), "RS256", mine.getPublic(), "http://inner", who[0], Instant.now());
        if (!r.startsWith("통과: ")) { reply(x, 400, "{\"error\":\"invalid_request\"}\n"); return; }
        String to = q.getOrDefault("audience", "");
        if (!MAY_CALL.getOrDefault(who[0], Set.of()).contains(to)) { reply(x, 400, "{\"error\":\"invalid_target\"}\n"); return; }
        exchanged++;
        reply(x, 200, "{\"access_token\":\"" + token(r.substring(4), to, who[0], to + ".read") + "\",\"issued_token_type\":"
            + "\"urn:ietf:params:oauth:token-type:access_token\",\"token_type\":\"Bearer\",\"expires_in\":" + SECONDS + "}\n");
    }

    static String token(String sub, String aud, String by, String scope) throws Exception {
        long t = Instant.now().getEpochSecond();
        return Jwt.sign("RS256", mine.getPrivate(), KID, "{\"iss\":\"http://inner\",\"sub\":\"" + sub + "\",\"aud\":\"" + aud
            + "\",\"iat\":" + t + ",\"exp\":" + (t + SECONDS) + (by == null ? "" : ",\"act\":{\"sub\":\"" + by + "\"},\"scope\":\"" + scope + "\"") + "}");
    }

    /** 바깥 토큰 서버의 공개 키. 한 번만 받아 와요. */
    static PublicKey outer;
    static synchronized PublicKey outer() throws Exception {
        if (outer != null) return outer;
        String j = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://issuer:9000/jwks.json")).build(),
            HttpResponse.BodyHandlers.ofString()).body();
        return outer = KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(num(Jwt.field(j, "n")), num(Jwt.field(j, "e"))));
    }

    static BigInteger num(String s) { return new BigInteger(1, Base64.getUrlDecoder().decode(s)); }
    static String text(BigInteger n) { byte[] b = n.toByteArray(); return Jwt.B64.encodeToString(b[0] == 0 ? Arrays.copyOfRange(b, 1, b.length) : b); }

    static String jwks() {
        RSAPublicKey p = (RSAPublicKey) mine.getPublic();
        return "{\"keys\":[{\"kty\":\"RSA\",\"use\":\"sig\",\"alg\":\"RS256\",\"kid\":\"" + KID + "\",\"n\":\"" + text(p.getModulus()) + "\",\"e\":\"" + text(p.getPublicExponent()) + "\"}]}\n";
    }

    static void deny(HttpExchange x, String why) throws Exception { x.getResponseHeaders().set("WWW-Authenticate", "Bearer"); System.out.println(why); reply(x, 401, "{\"error\":\"unauthorized\"}\n"); }

    static String[] basic(String h) {
        if (h == null || !h.startsWith("Basic ")) return null;
        String[] p = new String(Base64.getDecoder().decode(h.substring(6))).split(":", 2); return p.length == 2 ? p : null;
    }

    static Map<String, String> form(String b) {
        Map<String, String> m = new HashMap<>();
        for (String kv : b.split("&")) { String[] p = kv.split("=", 2); if (p.length == 2) m.put(p[0], URLDecoder.decode(p[1], StandardCharsets.UTF_8)); }
        return m;
    }

    interface Work { void run(HttpExchange x) throws Exception; }
    static void safe(HttpExchange x, Work w) { try { w.run(x); } catch (Exception e) { e.printStackTrace(); try { reply(x, 500, "" + e); } catch (Exception f) { x.close(); } } }

    static void reply(HttpExchange x, int code, String body) throws java.io.IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8); x.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b); x.close();
    }

    static KeyPair keys() {
        try { KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); return g.generateKeyPair(); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
