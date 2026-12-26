package ride;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import kit.Web;

/** 로그인 한 번에 쓰는 값과 주고받는 요청. 실험마다 칸 하나를 바꿔 보내요. 값의 원문은 찍지 않아요. */
public final class Trip {
    public final String state = random(), nonce = random(), verifier = random();
    public final Map<String, String> ask = new LinkedHashMap<>();
    public Trip(String client, String callback, String scope) {
        ask.put("response_type", "code"); ask.put("client_id", client); ask.put("redirect_uri", callback); ask.put("scope", scope); ask.put("state", state);
        if (scope.contains("openid")) ask.put("nonce", nonce);
        ask.put("code_challenge", s256(verifier)); ask.put("code_challenge_method", "S256");
    }
    public Trip() { this(Ride.CLIENT, Ride.CALLBACK, "openid rental.read rental.return"); }

    /** 브라우저가 인가 서버로 가요. 로그인한 브라우저면 코드를 들고 돌아와요. */
    public Web.Reply go(Web.Caller browser) { return browser.get("/oauth2/authorize?" + Web.form(ask), "Accept", "text/html"); }
    /** 코드를 토큰으로 바꿀 때 보낼 칸. */
    public Map<String, String> swap(String code) {
        var m = new LinkedHashMap<String, String>(); m.put("grant_type", "authorization_code"); m.put("code", code); m.put("redirect_uri", ask.get("redirect_uri")); m.put("client_id", ask.get("client_id")); m.put("code_verifier", verifier); return m;
    }

    public static String random() { byte[] b = new byte[32]; new SecureRandom().nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    public static String s256(String v) {
        try { return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(v.getBytes(java.nio.charset.StandardCharsets.US_ASCII))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    public static String basic(String id, String secret) { return "Basic " + Base64.getEncoder().encodeToString((id + ":" + secret).getBytes()); }
    /** JSON의 글자 칸 하나. */
    public static String field(String json, String name) { var m = java.util.regex.Pattern.compile("\"" + name + "\":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json); return m.find() ? m.group(1).replace("\\/", "/") : null; }
    /** 토큰의 내용(검증 없이 읽기만). */
    public static String payload(String jwt) { return new String(Base64.getUrlDecoder().decode(jwt.split("\\.")[1])); }
}
