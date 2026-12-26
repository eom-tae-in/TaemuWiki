package capstone.accept;

import capstone.contract.Contract;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jwt.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.function.*;
import java.util.regex.Pattern;

/** 인수 시험의 손. 앱, 브라우저, 운영자처럼 바깥에서 부르고, 근거는 DB와 장치에서 읽어요. */
final class Lab implements AutoCloseable {
    static final String AUTH = env("RIDE_AUTHURL"), API = env("RIDE_APIURL"), WEB = env("RIDE_WEBURL"), OUTSIDE = env("RIDE_OUTSIDEURL");
    static final String BACK = "https://app.example.test/callback", ALL = "openid rental.read rental.return rental.rent work.move";
    static final int LIFE = Integer.parseInt(env("RIDE_ACCESSSECONDS")), SKEW = 5;
    final Connection auth, rental;
    private final String password = env("RIDE_LABPASSWORD");
    private int people = 0;

    Lab() throws Exception { auth = DriverManager.getConnection(env("AUTH_DB")); rental = DriverManager.getConnection(env("API_DB")); }
    static String env(String k) { return Objects.requireNonNull(System.getenv(k), k); }

    // ---- HTTP ----
    record Got(int status, String body, HttpHeaders headers) {
        String json(String field) { var m = Pattern.compile("\"" + field + "\"\\s*:\\s*\"?([^\",}]*)").matcher(body); return m.find() ? m.group(1) : null; }
        URI to() { return URI.create(headers.firstValue("Location").orElse("")); }
    }
    static final HttpClient PLAIN = client(null);
    static HttpClient client(CookieManager jar) {
        var b = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(2)).proxy(HttpClient.Builder.NO_PROXY).followRedirects(HttpClient.Redirect.NEVER);
        return (jar == null ? b : b.cookieHandler(jar)).build();
    }
    static Got send(HttpClient c, String method, String url, String body, String... headers) throws Exception {
        var b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10));
        if (body != null && Arrays.stream(headers).noneMatch("Content-Type"::equals)) b.header("Content-Type", body.startsWith("{") ? "application/json" : "application/x-www-form-urlencoded");
        for (int i = 0; i < headers.length; i += 2) b.header(headers[i], headers[i + 1]);
        var r = c.send(b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
        return new Got(r.statusCode(), r.body(), r.headers());
    }
    static String form(String... kv) {
        var s = new StringJoiner("&");
        for (int i = 0; i < kv.length; i += 2) s.add(URLEncoder.encode(kv[i], StandardCharsets.UTF_8) + "=" + URLEncoder.encode(kv[i + 1], StandardCharsets.UTF_8));
        return s.toString();
    }
    static String param(URI u, String name) { for (String p : Objects.requireNonNullElse(u.getRawQuery(), "").split("&")) if (p.startsWith(name + "=")) return URLDecoder.decode(p.substring(name.length() + 1), StandardCharsets.UTF_8); return null; }

    // ---- 앱과 브라우저 ----
    static class Browser {
        final CookieManager jar = new CookieManager(null, CookiePolicy.ACCEPT_ALL); final HttpClient http = client(jar);
        Got get(String url, String... h) throws Exception { return send(http, "GET", url, null, h); }
        Got post(String url, String body, String... h) throws Exception { return send(http, "POST", url, body, h); }
        String cookie(String host, String name) { return jar.getCookieStore().getCookies().stream().filter(c -> c.getName().equals(name) && host.contains(c.getDomain())).map(HttpCookie::getValue).findFirst().orElse(""); }
        /** 인가 서버의 로그인 화면을 채워 보내고, 다음 주소를 받아요. */
        Got signIn(URI loginPage, String who, String password) throws Exception {
            var m = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(get(loginPage.toString()).body()); m.find();
            return post(AUTH + "/login", form("username", who, "password", password, "_csrf", m.group(1)));
        }
        /** 인가 서버의 내 계정 화면에서 부르는 요청. */
        Got mine(String method, String path, String json) throws Exception {
            get(AUTH + "/me/devices");
            return send(http, method, AUTH + path, json, "X-XSRF-TOKEN", cookie(AUTH, "XSRF-TOKEN"));
        }
        Got bff(String method, String path) throws Exception {
            if (cookie(WEB, "XSRF-TOKEN").isEmpty()) get(WEB + "/");
            return send(http, method, WEB + path, null, "X-XSRF-TOKEN", cookie(WEB, "XSRF-TOKEN"));
        }
        int bye() throws Exception {
            var m = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(get(AUTH + "/logout").body()); m.find();
            return post(AUTH + "/logout", form("_csrf", m.group(1))).status();
        }
    }
    record Tokens(String access, String refresh, String id, boolean portal) {
        String claim(String name) throws Exception { return String.valueOf(SignedJWT.parse(access).getJWTClaimsSet().getClaim(name)); }
        String sid() throws Exception { return claim(Contract.SID); }
    }
    /** 앱의 로그인 하나. 코드와 검증값을 함께 들고 있어요. */
    record Code(String code, String verifier, boolean portal) {
        Got exchange() throws Exception { return exchange(verifier); }
        Got exchange(String v) throws Exception { return token(portal, "grant_type", "authorization_code", "code", code, "redirect_uri", portal ? PORTAL : BACK, "code_verifier", v); }
    }
    /** 앱은 이름만 대고, 화면 서버는 비밀값으로 증명해요. 직원의 토큰은 시험이 화면 서버 자리에서 받아요. */
    static Got token(boolean portal, String... form) throws Exception {
        if (!portal) return send(PLAIN, "POST", AUTH + "/oauth2/token", form(form) + "&" + form("client_id", Contract.MOBILE_APP));
        return send(PLAIN, "POST", AUTH + "/oauth2/token", form(form), "Authorization", "Basic " + Base64.getEncoder().encodeToString((Contract.WEB_APP + ":" + env("RIDE_WEBSECRET")).getBytes()));
    }
    static final String PORTAL = WEB + "/login/oauth2/code/ride";
    static String askUrl(String verifier, String state, String redirect, String device) throws Exception {
        boolean portal = redirect.equals(PORTAL);
        return AUTH + "/oauth2/authorize?" + form("response_type", "code", "client_id", portal ? Contract.WEB_APP : Contract.MOBILE_APP, "redirect_uri", redirect, "scope", portal ? "openid rental.read rental.return region.manage rental.inspect" : ALL, "state", state, "nonce", random(),
                "code_challenge", Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes())), "code_challenge_method", "S256", "device", device);
    }
    Code code(Browser b, String who, String device) throws Exception { return code(b, who, device, password, BACK); }
    Code code(Browser b, String who, String device, String secret, String back) throws Exception {
        String verifier = random() + random(), state = random();
        var r = b.get(askUrl(verifier, state, back, device), "Accept", "text/html");
        if (r.to().getPath().equals("/login")) { r = b.signIn(r.to(), who, secret); if (r.to().toString().contains("error")) return null; r = b.get(r.to().toString(), "Accept", "text/html"); }
        if (!r.to().toString().startsWith(back) || !state.equals(param(r.to(), "state"))) throw new IllegalStateException("콜백이 이상해요 " + r.status());
        return new Code(param(r.to(), "code"), verifier, back.equals(PORTAL));
    }
    static Tokens tokens(Got r) { return tokens(r, false); }
    static Tokens tokens(Got r, boolean portal) { return r.status() == 200 ? new Tokens(r.json("access_token"), r.json("refresh_token"), r.json("id_token"), portal) : null; }
    Tokens app(String who, String device) throws Exception { return tokens(code(new Browser(), who, device).exchange()); }
    /** 직원의 로그인. 관리와 조사 범위는 화면 서버로 들어올 때만 나와요. */
    Tokens staff(Browser b, String who) throws Exception { return tokens(code(b, who, "", password, PORTAL).exchange(), true); }
    static Got refresh(Tokens t) throws Exception { return token(t.portal(), "grant_type", "refresh_token", "refresh_token", t.refresh()); }
    static Got api(String method, String path, String token, String... rest) throws Exception {
        var h = new ArrayList<>(token == null ? List.<String>of() : List.of("Authorization", "Bearer " + token)); String body = null;
        for (int i = 0; i < rest.length; i++) if (rest[i].startsWith("{")) body = rest[i]; else { h.add(rest[i]); h.add(rest[++i]); }
        return send(PLAIN, method, API + path, body, h.toArray(String[]::new));
    }
    /** 화면 서버로 로그인. 인가 서버의 로그인 화면을 거쳐 돌아와요. */
    Browser web(String who) throws Exception {
        var b = new Browser(); var r = b.get(WEB + "/oauth2/authorization/ride"); r = b.get(r.to().toString(), "Accept", "text/html");
        r = b.signIn(r.to(), who, password); r = b.get(r.to().toString(), "Accept", "text/html"); r = b.get(r.to().toString());
        if (r.status() != 302 || !r.to().getPath().equals("/")) throw new IllegalStateException("화면 로그인 실패 " + r.status() + " " + r.to());
        return b;
    }
    String again() { return "{\"password\":\"" + password + "\"}"; }
    String again(String more) { return "{\"password\":\"" + password + "\"," + more + "}"; }
    /** 인가 서버의 진짜 키로 서명하되, 내용은 우리가 정해요. 문이 무엇을 보는지 알아보는 데만 써요. */
    static String forge(String who, String type, String audience, String scope) throws Exception { return forge(who, type, audience, scope, 0); }
    static String forge(String who, String type, String audience, String scope, int secondsAgo) throws Exception {
        var key = JWKSet.load(Path.of(env("RIDE_KEYFILE")).toFile()).getKeys().getFirst().toRSAKey(); var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType(type)).keyID(key.getKeyID()).build(), new JWTClaimsSet.Builder().issuer(AUTH).subject(who).audience(audience).claim("client_id", Contract.MOBILE_APP)
                .claim("scope", scope).claim("sid", "forged-" + UUID.randomUUID()).claim("auth_time", now.getEpochSecond() - secondsAgo).jwtID(UUID.randomUUID().toString()).issueTime(java.util.Date.from(now)).expirationTime(java.util.Date.from(now.plusSeconds(60))).build());
        jwt.sign(new RSASSASigner(key)); return jwt.serialize();
    }
    static String random() { byte[] b = new byte[24]; new SecureRandom().nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }

    // ---- 시험마다 새 사람 ----
    /** 사람 하나. 소속 지역이 있으면 소속도 만들어요. */
    String person(String role, String region) throws Exception {
        String id = role.substring(0, 1).toLowerCase() + "-" + ++people;
        run(auth, "INSERT INTO member (id, email, secret, role) SELECT ?, ?, secret, ? FROM member WHERE id = 'u1'", id, id + "@mail.example.test", role);
        if (region != null) run(rental, "INSERT INTO membership VALUES (?, ?, ?, DATEADD(DAY, 1, CURRENT_TIMESTAMP))", id, region, role);
        return id;
    }
    /** 자전거 하나. 주인을 주면 20분 전에 빌린 대여도 만들어요. */
    String bike(String region, String owner) throws Exception {
        String n = "T" + ++people; run(rental, "INSERT INTO bike VALUES (?, ?, ?, '시험장')", region, n, owner == null ? "FREE" : "RENTED");
        if (owner != null) run(rental, "INSERT INTO rental (region, id, owner, bike, ask_key, state, started_at) VALUES (?, ?, ?, ?, ?, 'ACTIVE', DATEADD(MINUTE, -20, CURRENT_TIMESTAMP))", region, "R" + n, owner, n, "seed-" + n);
        return n;
    }
    static int run(Connection c, String sql, Object... v) throws SQLException { try (var s = c.prepareStatement(sql)) { for (int i = 0; i < v.length; i++) s.setObject(i + 1, v[i]); return s.executeUpdate(); } }
    static String one(Connection c, String sql, Object... v) throws SQLException { try (var s = c.prepareStatement(sql)) { for (int i = 0; i < v.length; i++) s.setObject(i + 1, v[i]); try (var r = s.executeQuery()) { return r.next() ? String.valueOf(r.getObject(1)) : null; } } }
    String state(String region, String id) throws SQLException { return one(rental, "SELECT state FROM rental WHERE region = ? AND id = ?", region, id); }
    String commands(String bike) throws SQLException { return one(rental, "SELECT COUNT(*) FROM lock_command WHERE bike = ?", bike); }
    static String moved(String bike) throws Exception { return send(PLAIN, "GET", OUTSIDE + "/lock/moved/" + bike, null).body(); }
    static void lock(String mode) throws Exception { send(PLAIN, "POST", OUTSIDE + "/lock/mode/" + mode, ""); }
    static List<String> pushed(String device) throws Exception { String b = send(PLAIN, "GET", OUTSIDE + "/push/" + device, null).body(); return b.equals("[]") ? List.of() : List.of(b.substring(1, b.length() - 1).split(",")); }

    interface Check { boolean ok() throws Exception; }
    /** 될 때까지 기다린 시간(ms). 기한을 넘기면 -1. */
    static long until(int limitMillis, Check c) throws Exception { long t = System.nanoTime(); while ((System.nanoTime() - t) / 1_000_000 < limitMillis) { if (c.ok()) return (System.nanoTime() - t) / 1_000_000; Thread.sleep(20); } return -1; }
    /** 프로세스 하나를 멈추거나 다시 켜요. */
    static void cap(String what, String name) throws Exception { var p = new ProcessBuilder("./cap", what, name).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD); p.environment().put("RUN_BUILT", "1"); if (p.start().waitFor() != 0) throw new IllegalStateException("cap " + what + " " + name); }
    @Override public void close() throws Exception { auth.close(); rental.close(); }

    // ---- 보여 주기 ----
    static int failed = 0;
    static String pad(String s, int w) { int n = 0; for (char c : s.toCharArray()) n += c >= 0x1100 ? 2 : 1; return s + " ".repeat(Math.max(1, w - n)); }
    static void title(String s) { System.out.println((first ? "" : "\n") + "== " + s); first = false; }
    private static boolean first = true;
    static void line(String name, Object seen) { System.out.println(pad(name, 46) + seen); }
    /** 본 것과 바란 것이 다르면 표시하고, 끝에 실패로 끝나요. */
    static void check(String name, Object wanted, Object seen) { boolean ok = String.valueOf(wanted).equals(String.valueOf(seen)); if (!ok) failed++; System.out.println(pad(name, 46) + seen + (ok ? "" : "   <- 바란 것: " + wanted)); }
}
