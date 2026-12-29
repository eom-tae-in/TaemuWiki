import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** 해시, HMAC, 암호화, 전자서명이 각각 무엇을 막는지 봐요. 모두 JDK에 든 구현이에요. */
public class Primitives {
    static final HexFormat HEX = HexFormat.of();
    static byte[] b(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    static String head(byte[] x) { return HEX.formatHex(x).substring(0, 16) + "… (" + x.length + "바이트)"; }

    public static void main(String[] args) throws Exception {
        String m = "{\"bike_id\":\"B17\"}", changed = "{\"bike_id\":\"B18\"}";

        System.out.println("[해시] 열쇠가 없어요. 누구나 계산해요");
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        System.out.println("  B17: " + head(sha.digest(b(m))));
        System.out.println("  B18: " + head(sha.digest(b(changed))));

        System.out.println("[HMAC] 같은 열쇠를 가진 쪽만 만들고, 같은 열쇠로 확인해요");
        SecretKey shared = KeyGenerator.getInstance("HmacSHA256").generateKey();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(shared);
        byte[] tag = mac.doFinal(b(m));
        System.out.println("  원래 본문: " + MessageDigest.isEqual(tag, mac.doFinal(b(m)))
            + ", 고친 본문: " + MessageDigest.isEqual(tag, mac.doFinal(b(changed))));

        System.out.println("[전자서명] 개인 열쇠로 만들고, 공개 열쇠로 확인해요");
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(pair.getPrivate());
        signer.update(b(m));
        byte[] signature = signer.sign();
        for (String text : List.of(m, changed)) {
            Signature check = Signature.getInstance("Ed25519");
            check.initVerify(pair.getPublic());
            check.update(b(text));
            System.out.println("  " + text + " → " + check.verify(signature));
        }

        System.out.println("[암호화] AES-256-GCM. 열쇠가 있어야 읽고, 고치면 알아차려요");
        KeyGenerator gen = KeyGenerator.getInstance("AES");
        gen.init(256);
        SecretKey key = gen.generateKey();
        byte[] first = encrypt(key, m), second = encrypt(key, m);
        System.out.println("  같은 본문을 두 번: " + head(first) + " / " + head(second));
        System.out.println("  풀기: " + decrypt(key, first));
        first[first.length - 1] ^= 1;                              // 한 비트만 고쳐요
        try { System.out.println("  고친 뒤 풀기: " + decrypt(key, first)); }
        catch (AEADBadTagException e) { System.out.println("  한 비트 고친 뒤 풀기: 거절 (" + e.getClass().getSimpleName() + ")"); }
    }

    static byte[] encrypt(SecretKey key, String text) throws Exception {
        byte[] nonce = new byte[12];
        new SecureRandom().nextBytes(nonce);                       // 같은 열쇠로 같은 값을 다시 쓰면 안 돼요
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
        byte[] body = c.doFinal(b(text)), out = Arrays.copyOf(nonce, 12 + body.length);
        System.arraycopy(body, 0, out, 12, body.length);
        return out;
    }

    static String decrypt(SecretKey key, byte[] data) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, data, 0, 12));
        return new String(c.doFinal(data, 12, data.length - 12), StandardCharsets.UTF_8);
    }
}
