import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** 인코딩, 해시, 암호화, MAC을 같은 글로 견줘 봐요.  java Crypto.java <이름>
 *  키와 논스를 고정한 것은 책과 같은 값을 보려고예요. 실제 코드에서는 SecureRandom으로 만들어요. */
public class Crypto {
    static final byte[] KEY = "0123456789abcdef".getBytes(), NONCE = "nonce-000001".getBytes();
    static final HexFormat HEX = HexFormat.of();

    static byte[] aes(int mode, byte[] key, byte[] nonce, byte[] data) throws Exception {
        var c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));    // 태그 128비트
        return c.doFinal(data);
    }
    static byte[] sha(byte[] data) throws Exception { return MessageDigest.getInstance("SHA-256").digest(data); }
    static byte[] hmac(String key, String text) throws Exception {
        var m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(key.getBytes(), "HmacSHA256"));
        return m.doFinal(text.getBytes());
    }
    static void show(String name, Object value) { System.out.println(name + "  " + value); }
    static String attempt(byte[] key, byte[] data) {
        try { return new String(aes(Cipher.DECRYPT_MODE, key, NONCE, data)); }
        catch (Exception e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
    }

    public static void main(String[] a) throws Exception {
        String text = "price=2000";
        switch (a[0]) {
            case "encode" -> {
                String b = Base64.getEncoder().encodeToString(text.getBytes());
                show("바꾸기  ", b);
                show("되돌리기", new String(Base64.getDecoder().decode(b)));
            }
            case "hash" -> {
                byte[] x = sha(text.getBytes()), y = sha("price=2001".getBytes());
                int diff = 0;
                for (int i = 0; i < 32; i++) diff += Integer.bitCount((x[i] ^ y[i]) & 255);
                show("price=2000", HEX.formatHex(x)); show("price=2001", HEX.formatHex(y));
                show("1MB의 0   ", sha(new byte[1 << 20]).length + "바이트"); show("다른 비트 ", diff + " / 256");
            }
            case "aes" -> {
                byte[] c = aes(Cipher.ENCRYPT_MODE, KEY, NONCE, text.getBytes());
                show("암호문     ", HEX.formatHex(c, 0, 10) + " + 태그 " + HEX.formatHex(c, 10, 26));
                show("맞는 키    ", attempt(KEY, c));
                show("틀린 키    ", attempt("0123456789abcdeX".getBytes(), c));
                c[6] ^= 1;
                show("한 비트 고침", attempt(KEY, c));
            }
            case "nonce" -> {                                        // 같은 키에 같은 논스를 두 번 쓰면
                byte[] x = aes(Cipher.ENCRYPT_MODE, KEY, NONCE, text.getBytes());
                byte[] y = aes(Cipher.ENCRYPT_MODE, KEY, NONCE, "price=9500".getBytes());
                byte[] out = new byte[10];
                for (int i = 0; i < 10; i++) out[i] = (byte) (x[i] ^ y[i] ^ text.charAt(i));
                show("키 없이 알아낸 글", new String(out));
            }
            case "mac" -> {
                show("해시, 누구나    ", HEX.formatHex(sha(text.getBytes()), 0, 8));
                show("HMAC, 키 secret ", HEX.formatHex(hmac("secret", text), 0, 8));
                show("HMAC, 키 guess  ", HEX.formatHex(hmac("guess", text), 0, 8));
            }
            case "slow" -> {                                         // 비밀번호용 해시는 일부러 느려요
                long t = System.nanoTime();
                for (int i = 0; i < 1_000_000; i++) sha("practice-1234".getBytes());
                double fast = (System.nanoTime() - t) / 1e6;
                t = System.nanoTime();
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec("practice-1234".toCharArray(), sha(new byte[1]), 600_000, 256));
                double slow = (System.nanoTime() - t) / 1e6;
                System.out.printf("SHA-256 백만 번 %.0fms, PBKDF2 한 번 %.0fms%n", fast, slow);
            }
        }
    }
}
