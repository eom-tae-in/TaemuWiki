import java.math.BigInteger;
import java.nio.file.*;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.time.Instant;
import java.util.*;
import java.util.regex.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** JWT를 라이브러리 없이 만들고 확인해요. 속을 보려는 것이라, 실제 서비스에서는 검증된 라이브러리를 써요. */
class Jwt {
    static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    static String enc(String s) { return B64.encodeToString(s.getBytes()); }
    static String dec(String s) { return new String(Base64.getUrlDecoder().decode(s)); }

    /** 헤더와 내용을 글자로 바꾸고, 그 글자에 서명을 붙여요. */
    static String sign(String alg, Key key, String kid, String claims) throws Exception {
        String head = enc("{\"alg\":\"" + alg + "\",\"typ\":\"JWT\",\"kid\":\"" + kid + "\"}") + "." + enc(claims);
        return head + "." + B64.encodeToString(signature(alg, key, head));
    }

    static byte[] signature(String alg, Key key, String head) throws Exception {
        if (alg.equals("HS256")) return hmac(key.getEncoded(), head);
        Signature s = Signature.getInstance(name(alg));
        s.initSign((PrivateKey) key); s.update(head.getBytes()); return s.sign();
    }

    static byte[] hmac(byte[] key, String head) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256")); return mac.doFinal(head.getBytes());
    }

    static String name(String alg) {
        return alg.equals("RS256") ? "SHA256withRSA" : "SHA256withECDSAinP1363Format";
    }

    /** 바르게 확인해요. 방식은 우리가 정하고, 토큰에 적힌 alg는 그것과 같은지만 봐요. */
    static String check(String token, String alg, Key key, String iss, String aud, Instant now) throws Exception {
        String[] p = token.split("\\.", -1);
        if (p.length != 3) return "거절: 모양이 틀림";
        String h = dec(p[0]);
        if (!alg.equals(field(h, "alg"))) return "거절: alg가 " + field(h, "alg");
        if (!verified(alg, key, p[0] + "." + p[1], Base64.getUrlDecoder().decode(p[2]))) return "거절: 서명이 틀림";
        String c = dec(p[1]);
        if (!iss.equals(field(c, "iss"))) return "거절: iss가 " + field(c, "iss");
        if (!aud.equals(field(c, "aud"))) return "거절: aud가 " + field(c, "aud");
        if (now.getEpochSecond() >= Long.parseLong(field(c, "exp"))) return "거절: 만료됨";
        return "통과: " + field(c, "sub");
    }

    static boolean verified(String alg, Key key, String head, byte[] sig) throws Exception {
        if (alg.equals("HS256")) return MessageDigest.isEqual(hmac(key.getEncoded(), head), sig);
        Signature s = Signature.getInstance(name(alg));
        s.initVerify((PublicKey) key); s.update(head.getBytes()); return s.verify(sig);
    }

    /** 하면 안 되는 확인: 토큰에 적힌 alg를 그대로 믿어요. */
    static String careless(String token, PublicKey key) throws Exception {
        String[] p = token.split("\\.", -1); String alg = field(dec(p[0]), "alg");
        byte[] sig = Base64.getUrlDecoder().decode(p[2]);
        boolean ok = switch (alg) {
            case "none" -> true;
            case "HS256" -> MessageDigest.isEqual(hmac(key.getEncoded(), p[0] + "." + p[1]), sig);
            default -> verified(alg, key, p[0] + "." + p[1], sig);
        };
        return ok ? "통과: " + field(dec(p[1]), "sub") : "거절: 서명이 틀림";
    }

    static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":\"?([^\",}]*)").matcher(json);
        return m.find() ? m.group(1) : "없음";
    }

    static String claims(String sub, String aud, Instant now) {
        long t = now.getEpochSecond();
        return "{\"iss\":\"https://auth.example.com\",\"sub\":\"" + sub + "\",\"aud\":\"" + aud
            + "\",\"iat\":" + t + ",\"exp\":" + (t + 300) + ",\"roles\":[\"GUEST\"]}";
    }

    public static void main(String[] a) throws Exception {
        SecretKeySpec hs = new SecretKeySpec(SecureRandom.getSeed(32), "HmacSHA256");
        KeyPairGenerator r = KeyPairGenerator.getInstance("RSA"); r.initialize(2048); KeyPair rs = r.generateKeyPair();
        KeyPairGenerator e = KeyPairGenerator.getInstance("EC"); e.initialize(new ECGenParameterSpec("secp256r1")); KeyPair es = e.generateKeyPair();
        String iss = "https://auth.example.com", aud = "https://api.example.com"; Instant now = Instant.now();
        String token = sign("RS256", rs.getPrivate(), "key-1", claims("mina", aud, now));
        switch (a[0]) {
            case "show" -> {
                String t = sign("HS256", hs, "key-1", claims("mina", aud, now)); String[] p = t.split("\\.");
                System.out.println("토큰   " + t + "\n헤더   " + dec(p[0]) + "\n내용   " + dec(p[1]) + "\n서명   " + p[2]);
            }
            case "size" -> {
                System.out.println("HS256  " + sign("HS256", hs, "key-1", claims("mina", aud, now)).length() + "글자");
                System.out.println("ES256  " + sign("ES256", es.getPrivate(), "key-1", claims("mina", aud, now)).length() + "글자");
                System.out.println("RS256  " + token.length() + "글자");
                String many = claims("mina", aud, now).replace("\"GUEST\"", String.join(",", Collections.nCopies(200, "\"SHOP_123_MANAGER\"")));
                System.out.println("권한 200개  " + sign("RS256", rs.getPrivate(), "key-1", many).length() + "글자");
            }
            case "check" -> {
                String[] p = token.split("\\."); PublicKey k = rs.getPublic();
                System.out.println("그대로            " + check(token, "RS256", k, iss, aud, now));
                String boss = p[0] + "." + enc(dec(p[1]).replace("mina", "boss")) + "." + p[2];
                System.out.println("이름을 고침       " + check(boss, "RS256", k, iss, aud, now));
                System.out.println("6분 뒤            " + check(token, "RS256", k, iss, aud, now.plusSeconds(360)));
                String other = sign("RS256", rs.getPrivate(), "key-1", claims("mina", "https://pay.example.com", now));
                System.out.println("다른 서버의 토큰  " + check(other, "RS256", k, iss, aud, now));
            }
            case "careless" -> {
                PublicKey k = rs.getPublic(); String c = enc(claims("boss", aud, now));
                String none = enc("{\"alg\":\"none\"}") + "." + c + ".";
                String mixed = sign("HS256", new SecretKeySpec(k.getEncoded(), "HmacSHA256"), "key-1", claims("boss", aud, now));
                System.out.println("서명 없는 토큰        alg를 믿음  " + careless(none, k) + "\n                      방식을 정함 " + check(none, "RS256", k, iss, aud, now));
                System.out.println("공개 키로 만든 HS256  alg를 믿음  " + careless(mixed, k) + "\n                      방식을 정함 " + check(mixed, "RS256", k, iss, aud, now));
            }
            case "time" -> {
                String c = claims("mina", aud, now);
                for (String alg : List.of("HS256", "RS256", "ES256")) {
                    Key priv = alg.equals("HS256") ? hs : alg.equals("RS256") ? rs.getPrivate() : es.getPrivate();
                    Key pub = alg.equals("HS256") ? hs : alg.equals("RS256") ? rs.getPublic() : es.getPublic();
                    String t = null; int n = 3000;
                    for (int i = 0; i < n; i++) { t = sign(alg, priv, "k", c); check(t, alg, pub, iss, aud, now); }
                    long s = System.nanoTime(); for (int i = 0; i < n; i++) t = sign(alg, priv, "k", c); long m = System.nanoTime();
                    for (int i = 0; i < n; i++) check(t, alg, pub, iss, aud, now); long f = System.nanoTime();
                    System.out.printf("%s  만들기 %4dµs  확인 %3dµs%n", alg, (m - s) / n / 1000, (f - m) / n / 1000);
                }
            }
        }
    }
}
