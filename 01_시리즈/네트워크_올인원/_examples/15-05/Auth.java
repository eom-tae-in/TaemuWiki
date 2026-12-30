import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Executors;

/** 접근 토큰(JWT)과 갱신 토큰을 주고, 갱신 토큰을 쓸 때마다 새것으로 바꿔 주는 서버. */
class Auth {
    /** 갱신 토큰 한 줄. 토큰 자체가 아니라 해시를 열쇠로 저장해요. family는 한 번의 로그인이에요. */
    record Row(String user, String family, long usedAt) { }

    static final Map<String, Row> rows = new HashMap<>();
    static final Set<String> ended = new HashSet<>();                     // 끝낸 로그인
    static final long GRACE = Long.parseLong(System.getenv().getOrDefault("GRACE", "0"));      // 초
    static final boolean ROTATE = !"off".equals(System.getenv("ROTATE"));
    static KeyPair key;

    public static void main(String[] a) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); key = g.generateKeyPair();
        HttpServer s = HttpServer.create(new InetSocketAddress(9000), 0);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        on(s, "/jwks.json", q -> new Reply(200, jwks()));
        on(s, "/login", q -> tokens(q.get("sub"), UUID.randomUUID().toString().substring(0, 8)));
        on(s, "/refresh", q -> refresh(q.get("refresh_token")));
        on(s, "/logout", q -> logout(q.get("refresh_token")));
        on(s, "/introspect", q -> introspect(q.get("token")));
        s.start();
    }

    /** 갱신: 처음 쓰는 토큰이면 새것을 주고, 이미 쓴 토큰이면 훔친 것으로 보고 그 로그인을 모두 끝내요. */
    static synchronized Reply refresh(String token) throws Exception {
        Row row = rows.get(hash(token)); long now = Instant.now().getEpochSecond();
        if (row == null || ended.contains(row.family)) return new Reply(400, "{\"error\":\"invalid_grant\"}");
        boolean again = row.usedAt > 0 && (GRACE == 0 || now - row.usedAt > GRACE);   // GRACE초 안의 두 번째는 봐줘요
        if (ROTATE && again) {
            ended.add(row.family);
            System.out.println("이미 쓴 갱신 토큰이 다시 왔어요. " + row.user + "의 로그인 " + row.family + "을 끝내요");
            return new Reply(400, "{\"error\":\"invalid_grant\"}");
        }
        rows.put(hash(token), new Row(row.user, row.family, row.usedAt > 0 ? row.usedAt : now));
        return ROTATE ? tokens(row.user, row.family) : new Reply(200, "{\"access_token\":\"" + access(row.user, row.family) + "\"}");
    }

    static synchronized Reply logout(String token) throws Exception {
        Row row = rows.get(hash(token)); if (row != null) ended.add(row.family);
        return new Reply(200, "");                                        // 없는 토큰이어도 200 (RFC 7009)
    }

    static synchronized Reply tokens(String user, String family) throws Exception {
        byte[] b = new byte[32]; new SecureRandom().nextBytes(b); String refresh = Jwt.B64.encodeToString(b);
        rows.put(hash(refresh), new Row(user, family, 0));
        return new Reply(200, "{\"access_token\":\"" + access(user, family) + "\",\"token_type\":\"Bearer\",\"expires_in\":300,\"refresh_token\":\"" + refresh + "\"}");
    }

    static String access(String user, String family) throws Exception {
        long t = Instant.now().getEpochSecond();
        return Jwt.sign("RS256", key.getPrivate(), "key-1", "{\"iss\":\"https://auth.example.com\",\"sub\":\"" + user + "\",\"aud\":\"https://api.example.com\",\"iat\":" + t
            + ",\"exp\":" + (t + 300) + ",\"sid\":\"" + family + "\",\"roles\":[\"GUEST\"]}");
    }

    /** 이 접근 토큰이 지금도 쓸 수 있는지 알려 줘요 (RFC 7662). */
    static synchronized Reply introspect(String token) throws Exception {
        String ok = Jwt.check(token, "RS256", key.getPublic(), "https://auth.example.com", "https://api.example.com", Instant.now());
        String c = ok.startsWith("통과") ? Jwt.dec(token.split("\\.")[1]) : "";
        if (c.isEmpty() || ended.contains(Jwt.field(c, "sid"))) return new Reply(200, "{\"active\":false}");
        return new Reply(200, "{\"active\":true," + c.substring(1));
    }

    static String hash(String s) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes())); }

    static String jwks() {
        RSAPublicKey p = (RSAPublicKey) key.getPublic(); byte[] n = p.getModulus().toByteArray();
        return "{\"keys\":[{\"kty\":\"RSA\",\"alg\":\"RS256\",\"kid\":\"key-1\",\"n\":\"" + Jwt.B64.encodeToString(n[0] == 0 ? Arrays.copyOfRange(n, 1, n.length) : n) + "\",\"e\":\"AQAB\"}]}";
    }

    record Reply(int code, String body) { }
    interface Work { Reply run(Map<String, String> form) throws Exception; }

    static void on(HttpServer s, String path, Work w) {
        s.createContext(path, x -> {
            Map<String, String> form = new HashMap<>();
            for (String kv : new String(x.getRequestBody().readAllBytes()).split("&")) { String[] p = kv.split("=", 2); if (p.length == 2) form.put(p[0], p[1]); }
            Reply r; try { r = w.run(form); } catch (Exception e) { r = new Reply(500, "" + e); }
            byte[] b = r.body.getBytes("UTF-8"); x.getResponseHeaders().set("Content-Type", "application/json"); x.getResponseHeaders().set("Cache-Control", "no-store");
            x.sendResponseHeaders(r.code, b.length == 0 ? -1 : b.length); if (b.length > 0) x.getResponseBody().write(b); x.close();
        });
    }
}
