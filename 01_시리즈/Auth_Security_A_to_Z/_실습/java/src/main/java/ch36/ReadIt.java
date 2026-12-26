package ch36;

import static kit.Kit.*;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jwt.*;
import ride.*;

/** 토큰을 읽는 것과 믿는 것은 달라요. 토큰 원문은 찍지 않아요. */
public class ReadIt {
    static final RSAKey KEY = Keys.newKey();

    // #region readers
    /** 가운데 칸을 풀어 읽기만 해요. */
    static String readOnly(String token) {
        return Trip.field(Trip.payload(token), "scope");
    }
    /** 어떤 방법으로 확인할지를 토큰의 첫 칸에게 물어요. */
    static String asTokenSays(String token) throws Exception {
        String[] p = token.split("\\.", -1);
        String alg = Trip.field(text(p[0]), "alg");
        boolean ok = switch (alg) {
            case "none" -> true;
            case "HS256" -> hmac(p[0] + "." + p[1],  // 공개키를 비밀처럼 써요
                    KEY.toRSAPublicKey().getEncoded()).equals(p[2]);
            default -> SignedJWT.parse(token).verify(new RSASSAVerifier(KEY));
        };
        return ok ? Trip.field(Trip.payload(token), "scope") : "거절";
    }
    /** 쓸 방법과 키를 우리가 정해 둬요. */
    static String asWeDecided(String token) {
        try { return DECODER.decode(token).getClaimAsString("scope"); }
        catch (JwtException e) { return "거절"; }
    }
    // #endregion
    static final NimbusJwtDecoder DECODER = decoder();
    static NimbusJwtDecoder decoder() {
        try { var d = NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).signatureAlgorithm(org.springframework.security.oauth2.jose.jws.SignatureAlgorithm.RS256).validateType(false).build(); d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(Ride.ISSUER).audience(Ride.API).clientId(Ride.CLIENT).build()); return d; } catch (JOSEException e) { throw new IllegalStateException(e); }
    }
    static String text(String part) { return new String(Base64.getUrlDecoder().decode(part), StandardCharsets.UTF_8); }
    static String b64(String s) { return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    static String hmac(String data, byte[] key) throws Exception { var m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key, "HmacSHA256")); return Base64.getUrlEncoder().withoutPadding().encodeToString(m.doFinal(data.getBytes(StandardCharsets.US_ASCII))); }

    public static void main(String[] args) throws Exception {
        var encoder = new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableJWKSet<>(new com.nimbusds.jose.jwk.JWKSet(KEY)));
        String token = Mint.access(encoder, "u1", Ride.READ); String[] p = token.split("\\."); String head = text(p[0]), body = text(p[1]); int[] w = {12, 44};
        row(w, "첫 칸", "키 없이 읽은 값"); for (String n : List.of("typ", "alg")) row(w, n, Trip.field(head, n));
        say(""); row(w, "가운데 칸", "키 없이 읽은 값"); for (String n : List.of("iss", "sub", "client_id", "scope")) row(w, n, Trip.field(body, n)); row(w, "aud", body.replaceAll(".*\"aud\":\\[?\"([^\"]*)\".*", "$1"));

        String more = body.replace(Ride.READ, Ride.RETURN);
        var bad = new LinkedHashMap<String, String>(); bad.put("그대로", token); bad.put("범위를 반납으로 고침", p[0] + "." + b64(more) + "." + p[2]);
        String none = b64("{\"alg\":\"none\"}") + "." + b64(more) + "."; bad.put("서명 없음(alg none)", none);
        String h = b64("{\"alg\":\"HS256\"}") + "." + b64(more); bad.put("공개키로 만든 HS256", h + "." + hmac(h, KEY.toRSAPublicKey().getEncoded()));
        int[] v = {24, 16, 20, 16}; say(""); row(v, "보낸 토큰", "읽기만", "토큰이 시키는 대로", "정해 둔 대로");
        for (var e : bad.entrySet()) row(v, e.getKey(), readOnly(e.getValue()), asTokenSays(e.getValue()), asWeDecided(e.getValue()));

        var sealed = new JWEObject(new JWEHeader(JWEAlgorithm.RSA_OAEP_256, EncryptionMethod.A256GCM), new Payload(token)); sealed.encrypt(new RSAEncrypter(KEY.toRSAPublicKey())); String jwe = sealed.serialize();
        int[] z = {26, 8, 8, 18}; say(""); row(z, "토큰의 모양", "칸 수", "글자", "키 없이 sub 읽기"); row(z, "서명한 JWT(JWS)", 3, token.length(), Trip.field(body, "sub")); String hidden; try { hidden = String.valueOf(Trip.field(text(jwe.split("\\.")[1]), "sub")); } catch (Exception e) { hidden = "못 읽음"; } row(z, "암호화한 JWT(JWE)", jwe.split("\\.").length, jwe.length(), hidden.equals("null") ? "못 읽음" : hidden); row(z, "뜻 없는 글자(불투명)", 1, Trip.random().length(), "뜻이 없음");
    }
}
