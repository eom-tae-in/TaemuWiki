import com.sun.net.httpserver.*;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.*;

/** 토큰을 주는 서버의 흉내. 서명은 옆 파일 Jwt.java로 하고, 확인할 공개 키는 /jwks.json에 내놓아요. */
class Issuer {
    static final Map<String, KeyPair> keys = new TreeMap<>();
    static Set<String> shown = new TreeSet<>(Set.of("key-1"));   // jwks.json에 보이는 키
    static int asked = 0;

    public static void main(String[] a) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048);
        for (String kid : List.of("key-1", "key-2")) keys.put(kid, g.generateKeyPair());
        HttpServer s = HttpServer.create(new InetSocketAddress(9000), 0);
        s.createContext("/jwks.json", x -> { asked++; reply(x, "application/json", jwks()); });
        // /token?sub=mina&kid=key-1&aud=…&roles=GUEST&seconds=300
        s.createContext("/token", x -> { try { reply(x, "text/plain", token(query(x))); } catch (Exception e) { e.printStackTrace(); reply(x, "text/plain", "" + e); } });
        s.createContext("/show", x -> { shown = new TreeSet<>(List.of(query(x).get("kid").split(","))); reply(x, "text/plain", "보이는 키 " + shown + "\n"); });
        s.createContext("/asked", x -> reply(x, "text/plain", "jwks.json을 " + asked + "번 줬어요\n"));
        s.start();
    }

    static String token(Map<String, String> q) throws Exception {
        String kid = q.getOrDefault("kid", "key-1"); long t = Instant.now().getEpochSecond();
        KeyPair k = keys.get(kid); if (k == null) k = keys.get("key-1");
        String roles = "\"" + String.join("\",\"", q.getOrDefault("roles", "GUEST").split(",")) + "\"";
        return Jwt.sign("RS256", k.getPrivate(), kid, "{\"iss\":\"https://auth.example.com\",\"sub\":\"" + q.getOrDefault("sub", "mina")
            + "\",\"aud\":\"" + q.getOrDefault("aud", "https://api.example.com") + "\",\"iat\":" + t
            + ",\"exp\":" + (t + Long.parseLong(q.getOrDefault("seconds", "300"))) + ",\"roles\":[" + roles + "]}");
    }

    static String jwks() {
        StringJoiner j = new StringJoiner(",", "{\"keys\":[", "]}\n");
        for (String kid : shown) {
            RSAPublicKey p = (RSAPublicKey) keys.get(kid).getPublic();
            j.add("{\"kty\":\"RSA\",\"use\":\"sig\",\"alg\":\"RS256\",\"kid\":\"" + kid + "\",\"n\":\"" + num(p.getModulus()) + "\",\"e\":\"" + num(p.getPublicExponent()) + "\"}");
        }
        return j.toString();
    }

    static String num(BigInteger n) {
        byte[] b = n.toByteArray(); return Jwt.B64.encodeToString(b[0] == 0 ? Arrays.copyOfRange(b, 1, b.length) : b);
    }

    static Map<String, String> query(HttpExchange x) {
        Map<String, String> m = new HashMap<>(); String q = x.getRequestURI().getQuery();
        if (q != null) for (String kv : q.split("&")) { String[] p = kv.split("=", 2); m.put(p[0], p.length > 1 ? p[1] : ""); }
        return m;
    }

    static void reply(HttpExchange x, String type, String body) throws java.io.IOException {
        byte[] b = body.getBytes("UTF-8"); x.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close();
    }
}
