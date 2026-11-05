import java.nio.charset.StandardCharsets;
import java.security.*;
import java.text.Normalizer;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/**
 * 24-05 비밀번호 저장 — 실습 (사용자와 비밀번호는 모두 이 파일이 만든 연습용이에요)
 *   ① 솔트 없는 해시: 같은 비밀번호 = 같은 해시, 미리 계산한 사전으로 즉시 역추적
 *   ② 솔트: 같은 비밀번호도 다른 해시
 *   ③ 속도: SHA-256 한 번 vs PBKDF2(60만 번) — 공격자가 1초에 시험할 수 있는 개수
 *   ④ 저장 형식과 로그인 때 재해시(옛 설정 → 새 설정), 일정 시간 비교
 *   ⑤ 페퍼(서버 비밀 키)와 유니코드 정규화
 * 실행: java -Dstdout.encoding=UTF-8 PasswordLab.java
 */
public class PasswordLab {
    static final SecureRandom RNG = new SecureRandom();
    static final Base64.Encoder B64 = Base64.getEncoder().withoutPadding();
    static final Base64.Decoder D64 = Base64.getDecoder();
    static final int CURRENT_ITER = 600_000;

    public static void main(String[] args) throws Exception {
        unsalted();
        salted();
        speed();
        formatAndUpgrade();
        pepperAndUnicode();
    }

    static byte[] sha256(String s) throws Exception { return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)); }

    static byte[] pbkdf2(char[] pw, byte[] salt, int iter, String alg, int bits) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(pw, salt, iter, bits);
        try { return SecretKeyFactory.getInstance(alg).generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }                                          // 스펙 안의 비밀번호 복사본 지우기
    }

    // ① ------------------------------------------------------------------
    static void unsalted() throws Exception {
        System.out.println("① 솔트 없는 SHA-256으로 저장한 회원 표가 유출되면");
        Map<String, String> users = new LinkedHashMap<>();
        users.put("kim", "password123"); users.put("lee", "qwerty"); users.put("park", "password123"); users.put("choi", "Tr0ub4dor&3-한강");
        Map<String, String> table = new LinkedHashMap<>();
        for (var e : users.entrySet()) table.put(e.getKey(), HexFormat.of().formatHex(sha256(e.getValue())));
        table.forEach((u, h) -> System.out.printf("  %-5s %s…%n", u, h.substring(0, 16)));
        List<String> common = List.of("123456", "password", "123456789", "qwerty", "password123", "111111", "abc123", "iloveyou", "admin", "letmein");
        Map<String, String> precomputed = new HashMap<>();                                 // 흔한 비밀번호 → 해시, 미리 한 번만 계산해 둔 사전
        for (String c : common) precomputed.put(HexFormat.of().formatHex(sha256(c)), c);
        System.out.print("  흔한 비밀번호 10개로 미리 만든 사전에서 찾기 →");
        table.forEach((u, h) -> System.out.print(" " + u + "=" + precomputed.getOrDefault(h, "(못 찾음)")));
        System.out.println();
        System.out.println("  kim과 park의 해시가 같다 → 한 명을 알면 다른 한 명도: " + table.get("kim").equals(table.get("park")));
    }

    // ② ------------------------------------------------------------------
    static void salted() throws Exception {
        System.out.println("\n② 회원마다 무작위 솔트(16바이트)를 붙이면 — 같은 password123도");
        for (String u : List.of("kim", "park")) {
            byte[] salt = new byte[16];
            RNG.nextBytes(salt);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            System.out.printf("  %-5s 솔트 %s… 해시 %s…%n", u, HexFormat.of().formatHex(salt, 0, 6), HexFormat.of().formatHex(md.digest("password123".getBytes(StandardCharsets.UTF_8)), 0, 8));
        }
        System.out.println("  → 미리 만든 사전은 쓸모없고, 회원마다 따로 계산해야 해요. 하지만 SHA-256은 여전히 너무 빨라요(③).");
    }

    // ③ ------------------------------------------------------------------
    static void speed() throws Exception {
        System.out.println("\n③ 속도 — 비밀번호 후보 하나를 시험하는 데 드는 시간(이 컴퓨터, 코어 하나)");
        byte[] salt = new byte[16];
        RNG.nextBytes(salt);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] cand = "password123".getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < 200_000; i++) { md.update(salt); md.digest(cand); }                 // 데우기
        int n = 2_000_000;
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) { md.update(salt); md.digest(cand); }
        double shaPerSec = n / ((System.nanoTime() - t) / 1e9);
        System.out.printf("  솔트 + SHA-256 한 번          : 1초에 약 %,.0f개%n", shaPerSec);
        double ms600 = 0;
        for (int i = 0; i < 3; i++) { pbkdf2("warmup".toCharArray(), salt, 300_000, "PBKDF2WithHmacSHA256", 256); pbkdf2("warmup".toCharArray(), salt, 100_000, "PBKDF2WithHmacSHA512", 256); }   // JIT 데우기
        for (Object[] c : new Object[][] { { "PBKDF2WithHmacSHA256", 100_000 }, { "PBKDF2WithHmacSHA256", 600_000 }, { "PBKDF2WithHmacSHA512", 220_000 } }) {
            String alg = (String) c[0];
            int iter = (Integer) c[1];
            pbkdf2("password123".toCharArray(), salt, iter, alg, 256);                           // 데우기
            int k = 5;
            t = System.nanoTime();
            for (int i = 0; i < k; i++) pbkdf2("password123".toCharArray(), salt, iter, alg, 256);
            double ms = (System.nanoTime() - t) / 1e6 / k;
            if (iter == 600_000) ms600 = ms;
            System.out.printf("  %s %,7d번 : 한 번에 %5.0f ms → 1초에 약 %.1f개 (SHA-256 한 번보다 약 %,.0f배 느림)%n", alg.replace("PBKDF2With", "PBKDF2-"), iter, ms, 1000 / ms, shaPerSec * ms / 1000);
        }
        System.out.printf("  (계산) 흔한 비밀번호 10만 개를 회원 한 명에게 시험: 솔트+SHA-256이면 약 %.3f초, PBKDF2-SHA256 60만 번이면 약 %.1f시간(코어 하나)%n", 100_000 / shaPerSec, 100_000 * ms600 / 1000 / 3600);
    }

    // ④ ------------------------------------------------------------------
    static String hash(char[] pw, int iter) throws Exception {
        byte[] salt = new byte[16];
        RNG.nextBytes(salt);
        return "pbkdf2-sha256$" + iter + "$" + B64.encodeToString(salt) + "$" + B64.encodeToString(pbkdf2(pw, salt, iter, "PBKDF2WithHmacSHA256", 256));
    }

    /** 맞으면 true. 옛 설정으로 저장된 값이면 store에 새 설정으로 다시 저장해요. */
    static boolean login(Map<String, String> store, String user, char[] pw) throws Exception {
        String[] f = store.get(user).split("\\$");
        int iter = Integer.parseInt(f[1]);
        byte[] expected = D64.decode(f[3]), actual = pbkdf2(pw.clone(), D64.decode(f[2]), iter, "PBKDF2WithHmacSHA256", 256);
        boolean ok = MessageDigest.isEqual(expected, actual);                                     // 일정 시간 비교
        if (ok && iter < CURRENT_ITER) store.put(user, hash(pw, CURRENT_ITER));                   // 맞을 때만 평문을 알 수 있으니 이때 올려요
        return ok;
    }

    static void formatAndUpgrade() throws Exception {
        System.out.println("\n④ 저장 형식(알고리즘$반복$솔트$해시)과 로그인 때 재해시");
        Map<String, String> store = new LinkedHashMap<>();
        store.put("kim", hash("correct horse battery staple".toCharArray(), 100_000));          // 몇 년 전 설정으로 저장된 회원
        System.out.println("  저장된 값(옛 설정): " + store.get("kim"));
        System.out.println("  틀린 비밀번호로 로그인 → " + login(store, "kim", "correct horse battery stapler".toCharArray()) + ", 저장 값 그대로? " + store.get("kim").startsWith("pbkdf2-sha256$100000$"));
        System.out.println("  맞는 비밀번호로 로그인 → " + login(store, "kim", "correct horse battery staple".toCharArray()));
        System.out.println("  저장된 값(새 설정):   " + store.get("kim"));
        System.out.println("  새 설정으로 다시 로그인 → " + login(store, "kim", "correct horse battery staple".toCharArray()));
    }

    // ⑤ ------------------------------------------------------------------
    static void pepperAndUnicode() throws Exception {
        System.out.println("\n⑤ 페퍼와 유니코드 정규화");
        SecretKey pepper = KeyGenerator.getInstance("HmacSHA256").generateKey();               // DB가 아니라 비밀 저장소에 두는 서버 키
        byte[] salt = new byte[16];
        RNG.nextBytes(salt);
        byte[] inner = pbkdf2("qwerty".toCharArray(), salt, 100_000, "PBKDF2WithHmacSHA256", 256);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(pepper);
        byte[] stored = mac.doFinal(inner);                                                         // 해시 뒤에 페퍼로 HMAC
        byte[] guessWithoutPepper = pbkdf2("qwerty".toCharArray(), salt, 100_000, "PBKDF2WithHmacSHA256", 256);
        System.out.println("  DB만 유출: 공격자가 'qwerty'를 맞게 추측해 계산해도 저장 값과 같은가? " + MessageDigest.isEqual(stored, guessWithoutPepper) + "  (페퍼 키가 없으면 확인할 수 없어요)");

        String nfc = Normalizer.normalize("비밀번호한강", Normalizer.Form.NFC), nfd = Normalizer.normalize("비밀번호한강", Normalizer.Form.NFD);
        System.out.printf("  같은 글자 '비밀번호한강': NFC %d글자·%d바이트, NFD %d글자·%d바이트, equals? %s%n", nfc.length(), nfc.getBytes(StandardCharsets.UTF_8).length, nfd.length(), nfd.getBytes(StandardCharsets.UTF_8).length, nfc.equals(nfd));
        byte[] a = pbkdf2(nfc.toCharArray(), salt, 1000, "PBKDF2WithHmacSHA256", 256), b = pbkdf2(nfd.toCharArray(), salt, 1000, "PBKDF2WithHmacSHA256", 256);
        System.out.println("  정규화 없이 해시하면 같은 비밀번호인데 일치? " + MessageDigest.isEqual(a, b)
                + " | 둘 다 NFC로 바꾼 뒤에는? " + MessageDigest.isEqual(pbkdf2(Normalizer.normalize(nfd, Normalizer.Form.NFC).toCharArray(), salt, 1000, "PBKDF2WithHmacSHA256", 256), a));
    }
}
