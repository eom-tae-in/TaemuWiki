import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** 비밀번호를 빠른 해시로 저장하면 안 되는 이유와, 느린 해시로 저장하고 확인하는 방법이에요. */
public class Passwords {
    static final int ROUNDS = 600_000;                             // OWASP가 PBKDF2-HMAC-SHA256에 권하는 값
    static final HexFormat HEX = HexFormat.of();

    // region store
    static String store(char[] password) throws Exception {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return "pbkdf2-sha256$" + ROUNDS + "$" + HEX.formatHex(salt) + "$" + HEX.formatHex(slow(password, salt, ROUNDS));
    }

    static boolean matches(char[] password, String stored) throws Exception {
        String[] p = stored.split("\\$");                          // 방법, 횟수, 소금, 결과
        byte[] again = slow(password, HEX.parseHex(p[2]), Integer.parseInt(p[1]));
        return MessageDigest.isEqual(again, HEX.parseHex(p[3]));   // 걸리는 시간이 같은 비교
    }
    // endregion

    static byte[] slow(char[] password, byte[] salt, int rounds) throws Exception {
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(new PBEKeySpec(password, salt, rounds, 256)).getEncoded();
    }

    public static void main(String[] args) throws Exception {
        char[] pw = "correct horse battery".toCharArray();
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        String a = HEX.formatHex(sha.digest(new String(pw).getBytes(StandardCharsets.UTF_8)));
        String b = HEX.formatHex(sha.digest(new String(pw).getBytes(StandardCharsets.UTF_8)));
        System.out.println("SHA-256, 같은 비밀번호 두 사람: 저장된 값이 같나? " + a.equals(b));
        String u1 = store(pw), u2 = store(pw);
        System.out.println("PBKDF2,  같은 비밀번호 두 사람: 저장된 값이 같나? " + u1.equals(u2));
        System.out.println("저장된 모습: " + u1.substring(0, 60) + "…");
        System.out.println("맞는 비밀번호: " + matches(pw, u1) + ", 틀린 비밀번호: " + matches("wrong".toCharArray(), u1));

        byte[] in = new byte[16];
        long n = 0, start = System.nanoTime();
        while (System.nanoTime() - start < 1_000_000_000L) for (int i = 0; i < 1000; i++, n++) { in[0]++; sha.digest(in); }
        long t = System.nanoTime(); int k = 0;
        while (System.nanoTime() - t < 2_000_000_000L) { slow(pw, in, ROUNDS); k++; }
        double perSecond = k / ((System.nanoTime() - t) / 1e9);
        System.out.printf("CPU 하나로 1초에: SHA-256 %,d번, PBKDF2 60만 회 %.1f번%n", n, perSecond);
    }
}
