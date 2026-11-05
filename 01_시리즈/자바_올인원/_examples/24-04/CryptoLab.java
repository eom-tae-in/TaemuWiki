import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/**
 * 24-04 암호화 기초와 JCA — 실습 (JDK에 들어 있는 제공자만 써요)
 *   ① 제공자와 알고리즘   ② 해시: 눈사태 효과·속도   ③ MAC: 키가 있어야 만드는 지문
 *   ④ 대칭: "AES"의 기본은 ECB · AES-GCM과 위변조 탐지 · 같은 IV 재사용의 결과
 *   ⑤ 비대칭: RSA-OAEP 크기 한계, X25519 키 합의   ⑥ 서명: Ed25519·ECDSA·RSA 크기와 속도
 * 실행: java -Dstdout.encoding=UTF-8 CryptoLab.java
 */
public class CryptoLab {
    static final HexFormat HEX = HexFormat.of();
    static final SecureRandom RNG = new SecureRandom();

    public static void main(String[] args) throws Exception {
        providers();
        hashes();
        macs();
        symmetric();
        asymmetric();
        signatures();
    }

    // ① ------------------------------------------------------------------
    static void providers() {
        System.out.println("① 제공자(Provider) — JCA는 '무엇을'(API)과 '누가'(구현)를 나눠요");
        for (Provider p : Security.getProviders()) System.out.printf("  %-10s %-6s 서비스 %3d개%n", p.getName(), p.getVersionStr(), p.getServices().size());
        for (String[] s : new String[][] { { "Cipher", "AES/GCM/NoPadding" }, { "MessageDigest", "SHA-256" }, { "Signature", "Ed25519" }, { "KeyAgreement", "X25519" }, { "Mac", "HmacSHA256" } }) {
            try {
                Object o = switch (s[0]) {
                    case "Cipher" -> Cipher.getInstance(s[1]).getProvider();
                    case "MessageDigest" -> MessageDigest.getInstance(s[1]).getProvider();
                    case "Signature" -> Signature.getInstance(s[1]).getProvider();
                    case "KeyAgreement" -> KeyAgreement.getInstance(s[1]).getProvider();
                    default -> Mac.getInstance(s[1]).getProvider();
                };
                System.out.printf("  %s.getInstance(\"%s\") → %s%n", s[0], s[1], ((Provider) o).getName());
            } catch (GeneralSecurityException e) { System.out.println("  " + s[1] + " 없음"); }
        }
    }

    // ② ------------------------------------------------------------------
    static void hashes() throws Exception {
        System.out.println("\n② 해시 — 같은 입력은 같은 지문, 한 글자만 달라도 완전히 다른 지문");
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] a = sha.digest("송금 10000원".getBytes(StandardCharsets.UTF_8)), b = sha.digest("송금 10001원".getBytes(StandardCharsets.UTF_8));
        System.out.println("  SHA-256(\"송금 10000원\") = " + HEX.formatHex(a));
        System.out.println("  SHA-256(\"송금 10001원\") = " + HEX.formatHex(b));
        int diff = 0;
        for (int i = 0; i < a.length; i++) diff += Integer.bitCount((a[i] ^ b[i]) & 0xff);
        System.out.println("  256비트 중 다른 비트 " + diff + "개(절반 근처 = 눈사태 효과)");
        byte[] data = new byte[64 * 1024 * 1024];
        RNG.nextBytes(data);
        for (String alg : List.of("MD5", "SHA-1", "SHA-256", "SHA-512", "SHA3-256")) {
            MessageDigest md = MessageDigest.getInstance(alg);
            md.digest(Arrays.copyOf(data, 1 << 20));                                     // 데우기
            long t = System.nanoTime();
            byte[] d = md.digest(data);
            System.out.printf("  %-8s 길이 %3d비트, 64MB를 %4d ms (약 %4d MB/s)%n", alg, d.length * 8, (System.nanoTime() - t) / 1_000_000, (long) (64 / ((System.nanoTime() - t) / 1e9)));
        }
    }

    // ③ ------------------------------------------------------------------
    static void macs() throws Exception {
        System.out.println("\n③ MAC — 키가 있는 사람만 만들 수 있는 지문(위변조 + 출처 확인)");
        SecretKey key = KeyGenerator.getInstance("HmacSHA256").generateKey();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(key);
        byte[] msg = "amount=10000&to=kim".getBytes(StandardCharsets.UTF_8), tag = mac.doFinal(msg);
        byte[] forged = "amount=99999&to=kim".getBytes(StandardCharsets.UTF_8);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        System.out.println("  HMAC-SHA256 태그 " + tag.length + "바이트: " + HEX.formatHex(tag, 0, 8) + "…");
        System.out.println("  금액을 바꾼 메시지의 태그와 비교(MessageDigest.isEqual) → " + MessageDigest.isEqual(tag, mac.doFinal(forged)));
        System.out.println("  그냥 SHA-256(메시지)를 지문으로 쓰면: 공격자도 바꾼 메시지의 SHA-256을 계산할 수 있음 → " + HEX.formatHex(sha.digest(forged), 0, 8) + "…");
    }

    // ④ ------------------------------------------------------------------
    static void symmetric() throws Exception {
        System.out.println("\n④ 대칭 암호 — AES");
        SecretKey key = KeyGenerator.getInstance("AES").generateKey();
        byte[] blocks = "YELLOW SUBMARINEYELLOW SUBMARINE".getBytes(StandardCharsets.US_ASCII);      // 16바이트 블록 두 개가 같은 글자
        Cipher plain = Cipher.getInstance("AES");
        plain.init(Cipher.ENCRYPT_MODE, key);
        byte[] c = plain.doFinal(blocks);
        System.out.printf("  Cipher.getInstance(\"AES\")의 실제 변환 = %s → 평문 %d바이트, 암호문 %d바이트, 앞 블록 == 둘째 블록? %s  ← ECB: 같은 평문 블록은 같은 암호문%n",
                describe(plain), blocks.length, c.length, Arrays.equals(c, 0, 16, c, 16, 32));
        System.out.println("    암호문 블록: " + HEX.formatHex(c, 0, 16) + " | " + HEX.formatHex(c, 16, 32) + " | " + HEX.formatHex(c, 32, 48) + "(덧붙임 블록)");

        byte[] iv = new byte[12];
        RNG.nextBytes(iv);
        Cipher gcm = Cipher.getInstance("AES/GCM/NoPadding");
        gcm.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
        gcm.updateAAD("주문번호=42".getBytes(StandardCharsets.UTF_8));
        byte[] msg = "카드번호 끝자리 1234".getBytes(StandardCharsets.UTF_8);
        byte[] ct = gcm.doFinal(msg);
        System.out.printf("  AES/GCM: 평문 %d바이트 → 암호문 %d바이트(= 평문 + 인증 태그 16바이트), IV 12바이트는 따로 함께 보냄%n", msg.length, ct.length);
        System.out.println("    정상 복호화 → " + new String(decrypt(key, iv, ct, "주문번호=42"), StandardCharsets.UTF_8));
        byte[] flipped = ct.clone();
        flipped[3] ^= 1;
        System.out.println("    암호문 1비트 바꿈 → " + tryDecrypt(key, iv, flipped, "주문번호=42"));
        System.out.println("    추가 인증 데이터(AAD)를 '주문번호=43'으로 → " + tryDecrypt(key, iv, ct, "주문번호=43"));
        try { gcm.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv)); System.out.println("    같은 Cipher로 같은 키·IV 다시 init → 허용?"); }
        catch (InvalidAlgorithmParameterException e) { System.out.println("    같은 Cipher 객체로 같은 키·IV 다시 init → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }

        byte[] p1 = "내일 오전 9시 송금".getBytes(StandardCharsets.UTF_8), p2 = "비밀번호는 tiger7".getBytes(StandardCharsets.UTF_8);
        byte[] c1 = encrypt(key, iv, p1), c2 = encrypt(key, iv, p2);                     // 새 Cipher 객체 두 개, 같은 키·IV(실수)
        byte[] recovered = new byte[Math.min(p1.length, p2.length)];
        for (int i = 0; i < recovered.length; i++) recovered[i] = (byte) (c1[i] ^ c2[i] ^ p1[i]);   // 암호문 둘의 XOR = 평문 둘의 XOR
        System.out.println("    새 Cipher 객체로 같은 키·IV를 재사용하면: 첫 평문을 아는 사람이 키 없이 두 번째 평문을 복원 → \"" + new String(recovered, StandardCharsets.UTF_8) + "\"");
    }

    static String describe(Cipher c) throws Exception {
        return c.getAlgorithm() + "(파라미터 " + (c.getParameters() == null ? "없음(IV 없음)" : c.getParameters().getAlgorithm()) + ", 블록 " + c.getBlockSize() + "바이트)";
    }

    static byte[] encrypt(SecretKey k, byte[] iv, byte[] p) throws Exception { Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, k, new GCMParameterSpec(128, iv)); return c.doFinal(p); }

    static byte[] decrypt(SecretKey k, byte[] iv, byte[] ct, String aad) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, iv));
        c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        return c.doFinal(ct);
    }

    static String tryDecrypt(SecretKey k, byte[] iv, byte[] ct, String aad) {
        try { return "복호화됨: " + new String(decrypt(k, iv, ct, aad), StandardCharsets.UTF_8); }
        catch (Exception e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
    }

    // ⑤ ------------------------------------------------------------------
    static void asymmetric() throws Exception {
        System.out.println("\n⑤ 비대칭 — 공개 키로 잠그고 개인 키로 열기, 키 합의");
        KeyPair rsa = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        Cipher oaep = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        System.out.printf("  기본 키 크기: KeyPairGenerator(\"RSA\") %d비트, KeyPairGenerator(\"EC\") %s, KeyGenerator(\"AES\") %d비트%n",
                ((java.security.interfaces.RSAKey) rsa.getPublic()).getModulus().bitLength(),
                ((java.security.interfaces.ECKey) KeyPairGenerator.getInstance("EC").generateKeyPair().getPublic()).getParams().toString().replaceAll(" .*", ""),
                KeyGenerator.getInstance("AES").generateKey().getEncoded().length * 8);
        for (int n : new int[] { 318, 319 }) {
            oaep.init(Cipher.ENCRYPT_MODE, rsa.getPublic());
            try { System.out.printf("  RSA-%d OAEP(SHA-256)로 %d바이트 암호화 → 암호문 %d바이트%n", ((java.security.interfaces.RSAKey) rsa.getPublic()).getModulus().bitLength(), n, oaep.doFinal(new byte[n]).length); }
            catch (IllegalBlockSizeException e) { System.out.printf("  RSA OAEP로 %d바이트 → %s: %s  ← 큰 데이터는 AES 키만 RSA로 감싸요(하이브리드)%n", n, e.getClass().getSimpleName(), e.getMessage()); }
        }
        KeyPairGenerator x = KeyPairGenerator.getInstance("X25519");
        KeyPair alice = x.generateKeyPair(), bob = x.generateKeyPair();
        KeyAgreement ka = KeyAgreement.getInstance("X25519"), kb = KeyAgreement.getInstance("X25519");
        ka.init(alice.getPrivate()); ka.doPhase(bob.getPublic(), true);
        kb.init(bob.getPrivate()); kb.doPhase(alice.getPublic(), true);
        byte[] sa = ka.generateSecret(), sb = kb.generateSecret();
        System.out.printf("  X25519: 공개 키 %d바이트(인코딩 %d), 서로의 공개 키로 계산한 공유 비밀 %d바이트, 같은가? %s  ← 이 값을 바로 키로 쓰지 말고 KDF로(24-07)%n",
                32, alice.getPublic().getEncoded().length, sa.length, Arrays.equals(sa, sb));
    }

    // ⑥ ------------------------------------------------------------------
    static void signatures() throws Exception {
        System.out.println("\n⑥ 전자 서명 — 개인 키로 서명, 공개 키로 확인");
        byte[] doc = "계약서: 갑은 을에게 100만원을 지급한다".getBytes(StandardCharsets.UTF_8);
        byte[] tampered = "계약서: 갑은 을에게 900만원을 지급한다".getBytes(StandardCharsets.UTF_8);
        for (String[] s : new String[][] { { "Ed25519", "Ed25519", "" }, { "EC", "SHA256withECDSA", "secp256r1" }, { "RSA", "SHA256withRSA", "" }, { "RSA", "RSASSA-PSS", "pss" } }) {
            KeyPairGenerator g = KeyPairGenerator.getInstance(s[0]);
            if (s[2].equals("secp256r1")) g.initialize(new ECGenParameterSpec("secp256r1"));
            if (s[0].equals("RSA")) g.initialize(2048);
            long t0 = System.nanoTime();
            KeyPair kp = g.generateKeyPair();
            long gen = (System.nanoTime() - t0) / 1_000_000;
            Signature sig = Signature.getInstance(s[1]);
            if (s[2].equals("pss")) sig.setParameter(new PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1));
            byte[] sv = null;
            for (int i = 0; i < 20; i++) { sig.initSign(kp.getPrivate()); sig.update(doc); sv = sig.sign(); }   // 데우기
            long t = System.nanoTime();
            for (int i = 0; i < 200; i++) { sig.initSign(kp.getPrivate()); sig.update(doc); sv = sig.sign(); }
            double signUs = (System.nanoTime() - t) / 1e3 / 200;
            t = System.nanoTime();
            boolean ok = false;
            for (int i = 0; i < 200; i++) { sig.initVerify(kp.getPublic()); sig.update(doc); ok = sig.verify(sv); }
            double verifyUs = (System.nanoTime() - t) / 1e3 / 200;
            sig.initVerify(kp.getPublic()); sig.update(tampered);
            boolean bad = sig.verify(sv);
            System.out.printf("  %-16s 공개 키 %3d바이트 · 서명 %3d바이트 · 키 생성 %4d ms · 서명 %6.0f µs · 확인 %5.0f µs · 원문 %s · 바꾼 문서 %s%n",
                    s[1], kp.getPublic().getEncoded().length, sv.length, gen, signUs, verifyUs, ok, bad);
        }
    }
}
