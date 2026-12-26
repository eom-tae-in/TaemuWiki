package ch09;

import static java.nio.charset.StandardCharsets.UTF_8;
import static kit.Kit.*;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** 해시, HMAC, 서명, 암호화에 같은 글을 넣고 같은 공격을 해 봐요. */
public class FourTools {
    static final SecureRandom RANDOM = new SecureRandom();
    static byte[] random(int n) { byte[] b = new byte[n]; RANDOM.nextBytes(b); return b; }

    // #region hash
    /** 해시: 열쇠가 없어요. 누구나 같은 값을 만들어요. */
    static byte[] hash(byte[] text) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(text);
    }
    // #endregion
    // #region hmac
    /** HMAC: 만드는 쪽과 확인하는 쪽이 같은 비밀 열쇠를 가져요. */
    static byte[] hmac(SecretKey shared, byte[] text) throws Exception {
        var mac = Mac.getInstance("HmacSHA256"); mac.init(shared);
        return mac.doFinal(text);
    }
    // #endregion
    // #region sign
    /** 서명: 개인키로 만들고, 공개키로는 확인만 할 수 있어요. */
    static byte[] sign(KeyPair pair, byte[] text) throws Exception {
        var s = Signature.getInstance("Ed25519"); s.initSign(pair.getPrivate());
        s.update(text); return s.sign();
    }
    static boolean verify(KeyPair pair, byte[] text, byte[] mark) throws Exception {
        var s = Signature.getInstance("Ed25519"); s.initVerify(pair.getPublic());
        s.update(text); return s.verify(mark);
    }
    // #endregion
    // #region gcm
    /** AES-GCM: 내용을 숨기고, 고친 것도 알아채요. 번호(nonce)는 매번 새로 써요. */
    static byte[] seal(SecretKey key, byte[] nonce, byte[] text) throws Exception {
        var c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
        return c.doFinal(text);
    }
    static byte[] open(SecretKey key, byte[] nonce, byte[] box) throws Exception {
        var c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, nonce));
        return c.doFinal(box);
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        byte[] real = "u1에게 200점".getBytes(UTF_8), fake = "u1에게 900점".getBytes(UTF_8);
        var shared = new SecretKeySpec(random(32), "HmacSHA256"); var pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var key = new SecretKeySpec(random(32), "AES"); byte[] nonce = random(12), box = seal(key, nonce, real);

        // 공격 1: 내용만 고치고 표식은 그대로
        byte[] bent = box.clone(); bent[box.length - 20] ^= 1; String gcm;
        try { open(key, nonce, bent); gcm = "속음"; } catch (AEADBadTagException e) { gcm = "알아챔"; }
        int[] w = {34, 12, 12, 12, 12};
        row(w, "해 본 일", "해시", "HMAC", "서명", "AES-GCM");
        row(w, "내용만 고침", caught(MessageDigest.isEqual(hash(real), hash(fake))), caught(MessageDigest.isEqual(hmac(shared, real), hmac(shared, fake))), caught(verify(pair, fake, sign(pair, real))), gcm);
        // 공격 2: 열쇠 없이 고친 내용의 표식까지 새로 만듦
        var guess = new SecretKeySpec(random(32), "HmacSHA256"); var mine = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String again; try { open(key, nonce, seal(new SecretKeySpec(random(32), "AES"), nonce, fake)); again = "속음"; } catch (AEADBadTagException e) { again = "알아챔"; }
        row(w, "표식까지 새로 만듦(열쇠 없이)", caught(MessageDigest.isEqual(hash(fake), hash(fake))), caught(MessageDigest.isEqual(hmac(shared, fake), hmac(guess, fake))), caught(verify(pair, fake, sign(mine, fake))), again);
        // 확인하는 쪽이 스스로 만들 수 있나
        row(w, "확인하는 쪽이 만들 수 있나", "누구나", "예", "아니요", "예");
        row(w, "보낸 것에서 내용이 보이나", visible(real, real), visible(real, real), visible(real, real), visible(box, real));
        say("");
        say("같은 번호(nonce)로 두 글을 잠그면, 두 상자를 겹쳐 얻은 값이 두 글을 겹친 값과 %s", overlap(key, nonce, real, fake) ? "같아요" : "달라요");
        say("번호를 새로 쓰면 %s", overlapFresh(key, real, fake) ? "같아요" : "달라요");
    }
    static String caught(boolean accepted) { return accepted ? "속음" : "알아챔"; }
    static String visible(byte[] sent, byte[] text) { return new String(sent, UTF_8).contains(new String(text, UTF_8)) ? "보임" : "안 보임"; }
    static byte[] xor(byte[] a, byte[] b, int n) { byte[] o = new byte[n]; for (int i = 0; i < n; i++) o[i] = (byte) (a[i] ^ b[i]); return o; }
    static boolean overlap(SecretKey k, byte[] nonce, byte[] a, byte[] b) throws Exception { return java.util.Arrays.equals(xor(seal(k, nonce, a), seal(k, nonce, b), a.length), xor(a, b, a.length)); }
    static boolean overlapFresh(SecretKey k, byte[] a, byte[] b) throws Exception { return java.util.Arrays.equals(xor(seal(k, random(12), a), seal(k, random(12), b), a.length), xor(a, b, a.length)); }
}
