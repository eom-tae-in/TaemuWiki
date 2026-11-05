import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.KDF;
import javax.crypto.KEM;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.HKDFParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** 24-07 최신 보안 API: KEM(21) · KDF(25) · ML-KEM · ML-DSA(24). 모든 키는 실행할 때 새로 만들어요. */
public class NewApiLab {
    static final HexFormat HEX = HexFormat.of();
    static final SecureRandom RND = new SecureRandom();

    public static void main(String[] args) throws Exception {
        kemBasics();
        mlKem();
        hkdf();
        hybrid();
        signatures();
        speed();
    }

    // ① KEM — 받는 사람의 공개 키만으로 "공유 비밀 + 캡슐"을 만들어요
    static void kemBasics() throws Exception {
        System.out.println("① KEM(DHKEM, X25519) — 받는 사람 공개 키 하나로 비밀 키를 보내기");
        KeyPair bob = KeyPairGenerator.getInstance("X25519").generateKeyPair();
        KEM kem = KEM.getInstance("DHKEM");

        KEM.Encapsulated sent = kem.newEncapsulator(bob.getPublic()).encapsulate(0, 32, "AES");
        byte[] iv = new byte[12];
        RND.nextBytes(iv);
        byte[] box = gcm(Cipher.ENCRYPT_MODE, sent.key(), iv).doFinal("오늘 18시 납품".getBytes(StandardCharsets.UTF_8));
        System.out.println("  보내는 쪽: 키 " + sent.key().getAlgorithm() + " " + sent.key().getEncoded().length
                + "바이트, 캡슐 " + sent.encapsulation().length + "바이트, 암호문 " + box.length + "바이트");

        SecretKey got = kem.newDecapsulator(bob.getPrivate()).decapsulate(sent.encapsulation(), 0, 32, "AES");
        String plain = new String(gcm(Cipher.DECRYPT_MODE, got, iv).doFinal(box), StandardCharsets.UTF_8);
        System.out.println("  받는 쪽  : 캡슐을 열어 같은 키? " + MessageDigest.isEqual(sent.key().getEncoded(), got.getEncoded())
                + " → 복호화 '" + plain + "'");
        KEM.Encapsulated again = kem.newEncapsulator(bob.getPublic()).encapsulate();
        System.out.println("  같은 공개 키로 한 번 더: 캡슐이 같은가? " + Arrays.equals(sent.encapsulation(), again.encapsulation())
                + " (매번 새 임시 키)");
        System.out.println();
    }

    // ② ML-KEM — 양자 컴퓨터에도 버티도록 설계된 KEM
    static void mlKem() throws Exception {
        System.out.println("② ML-KEM(FIPS 203) — 크기와 '조용한 거절'");
        KEM kem = KEM.getInstance("ML-KEM");
        for (String p : new String[] {"ML-KEM-512", "ML-KEM-768", "ML-KEM-1024"}) {
            KeyPair kp = KeyPairGenerator.getInstance(p).generateKeyPair();
            KEM.Encapsulated e = kem.newEncapsulator(kp.getPublic()).encapsulate();
            System.out.printf("  %-11s 공개 키(인코딩) %4d바이트, 개인 키(인코딩) %4d바이트, 캡슐 %4d바이트, 공유 비밀 %d바이트%n", p,
                    kp.getPublic().getEncoded().length, kp.getPrivate().getEncoded().length, e.encapsulation().length,
                    e.key().getEncoded().length);
        }
        KeyPair x = KeyPairGenerator.getInstance("X25519").generateKeyPair();
        System.out.printf("  %-11s 공개 키(인코딩) %4d바이트, 캡슐 %4d바이트 (비교)%n", "X25519",
                x.getPublic().getEncoded().length,
                KEM.getInstance("DHKEM").newEncapsulator(x.getPublic()).encapsulate().encapsulation().length);

        KeyPair kp = KeyPairGenerator.getInstance("ML-KEM-768").generateKeyPair();
        KEM.Encapsulated e = kem.newEncapsulator(kp.getPublic()).encapsulate(0, 32, "AES");
        byte[] bad = e.encapsulation().clone();
        bad[100] ^= 1;
        SecretKey good = kem.newDecapsulator(kp.getPrivate()).decapsulate(e.encapsulation(), 0, 32, "AES");
        SecretKey wrong = kem.newDecapsulator(kp.getPrivate()).decapsulate(bad, 0, 32, "AES");
        System.out.println("  캡슐 1비트 변조 → 예외? 없음, 꺼낸 키가 원래와 같은가? "
                + Arrays.equals(e.key().getEncoded(), wrong.getEncoded()) + " (정상 캡슐은 "
                + Arrays.equals(e.key().getEncoded(), good.getEncoded()) + ")");
        byte[] iv = new byte[12];
        RND.nextBytes(iv);
        byte[] box = gcm(Cipher.ENCRYPT_MODE, e.key(), iv).doFinal("견적서".getBytes(StandardCharsets.UTF_8));
        try {
            gcm(Cipher.DECRYPT_MODE, wrong, iv).doFinal(box);
            System.out.println("  변조된 캡슐의 키로 복호화 → 성공?!");
        } catch (AEADBadTagException ex) {
            System.out.println("  변조된 캡슐의 키로 복호화 → AEADBadTagException (거절은 다음 단계에서 드러나요)");
        }
        System.out.println();
    }

    // ③ KDF API(HKDF) — RFC 5869 시험 벡터로 확인하고, 한 비밀에서 용도별 키 뽑기
    static void hkdf() throws Exception {
        System.out.println("③ KDF API(HKDF-SHA256)");
        byte[] ikm = new byte[22];
        Arrays.fill(ikm, (byte) 0x0b);
        byte[] salt = HEX.parseHex("000102030405060708090a0b0c");
        byte[] info = HEX.parseHex("f0f1f2f3f4f5f6f7f8f9");
        KDF hkdf = KDF.getInstance("HKDF-SHA256");
        byte[] okm = hkdf.deriveData(HKDFParameterSpec.ofExtract().addIKM(ikm).addSalt(salt).thenExpand(info, 42));
        String expected = "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865";
        System.out.println("  RFC 5869 시험 1: " + HEX.formatHex(okm).substring(0, 32) + "… 표준 값과 같은가? "
                + HEX.formatHex(okm).equals(expected));

        SecretKey prk = hkdf.deriveKey("Generic", HKDFParameterSpec.ofExtract().addIKM(ikm).addSalt(salt).extractOnly());
        byte[] okm2 = hkdf.deriveData(HKDFParameterSpec.expandOnly(prk, info, 42));
        System.out.println("  추출(extract) " + prk.getEncoded().length + "바이트 → 확장(expand) 따로 해도 같은가? "
                + Arrays.equals(okm, okm2));

        byte[] shared = new byte[32];
        RND.nextBytes(shared);
        SecretKey enc = hkdf.deriveKey("AES", HKDFParameterSpec.ofExtract().addIKM(shared)
                .thenExpand("order-service v1 enc".getBytes(StandardCharsets.UTF_8), 32));
        SecretKey mac = hkdf.deriveKey("HmacSHA256", HKDFParameterSpec.ofExtract().addIKM(shared)
                .thenExpand("order-service v1 mac".getBytes(StandardCharsets.UTF_8), 32));
        SecretKey enc2 = hkdf.deriveKey("AES", HKDFParameterSpec.ofExtract().addIKM(shared)
                .thenExpand("order-service v1 enc".getBytes(StandardCharsets.UTF_8), 32));
        System.out.println("  한 공유 비밀에서: " + enc.getAlgorithm() + " 키 · " + mac.getAlgorithm()
                + " 키, 둘이 같은가? " + Arrays.equals(enc.getEncoded(), mac.getEncoded()) + " | 같은 라벨로 다시 → 같은가? "
                + Arrays.equals(enc.getEncoded(), enc2.getEncoded()));
        try {
            hkdf.deriveData(HKDFParameterSpec.ofExtract().addIKM(shared).thenExpand(new byte[0], 255 * 32 + 1));
        } catch (Exception ex) {
            System.out.println("  최대 길이(255×32=8160바이트) 초과 → " + ex.getClass().getSimpleName());
        }
        System.out.println();
    }

    // ④ 하이브리드 — 고전 키 합의와 ML-KEM의 비밀을 함께 KDF에 넣기 (개념 실습)
    static void hybrid() throws Exception {
        System.out.println("④ 하이브리드(개념): X25519 비밀 + ML-KEM-768 비밀 → HKDF 하나로");
        KeyPair bobX = KeyPairGenerator.getInstance("X25519").generateKeyPair();
        KeyPair bobM = KeyPairGenerator.getInstance("ML-KEM-768").generateKeyPair();
        KEM.Encapsulated ex = KEM.getInstance("DHKEM").newEncapsulator(bobX.getPublic()).encapsulate();
        KEM.Encapsulated em = KEM.getInstance("ML-KEM").newEncapsulator(bobM.getPublic()).encapsulate();
        byte[] aliceKey = combine(em.key().getEncoded(), ex.key().getEncoded());

        byte[] sx = KEM.getInstance("DHKEM").newDecapsulator(bobX.getPrivate()).decapsulate(ex.encapsulation()).getEncoded();
        byte[] sm = KEM.getInstance("ML-KEM").newDecapsulator(bobM.getPrivate()).decapsulate(em.encapsulation()).getEncoded();
        byte[] bobKey = combine(sm, sx);
        System.out.println("  보낸 캡슐 합계 " + (ex.encapsulation().length + em.encapsulation().length) + "바이트 (X25519 "
                + ex.encapsulation().length + " + ML-KEM " + em.encapsulation().length + "), 양쪽 키가 같은가? "
                + MessageDigest.isEqual(aliceKey, bobKey));
        byte[] onlyX = combine(new byte[32], sx);
        System.out.println("  (가정) ML-KEM 쪽 비밀을 모르는 공격자가 X25519를 깼다면 같은 키를 만드나? "
                + MessageDigest.isEqual(aliceKey, onlyX) + " — 둘 다 깨야 해요");
        System.out.println();
    }

    static byte[] combine(byte[] pq, byte[] classic) throws Exception {
        byte[] ikm = new byte[pq.length + classic.length];
        System.arraycopy(pq, 0, ikm, 0, pq.length);
        System.arraycopy(classic, 0, ikm, pq.length, classic.length);
        return KDF.getInstance("HKDF-SHA256").deriveData(HKDFParameterSpec.ofExtract().addIKM(ikm)
                .thenExpand("lab hybrid".getBytes(StandardCharsets.UTF_8), 32));
    }

    // ⑤ ML-DSA — 양자 컴퓨터에도 버티도록 설계된 서명
    static void signatures() throws Exception {
        System.out.println("⑤ 서명: ML-DSA(FIPS 204)와 Ed25519");
        byte[] doc = "발주서 #2026-1029 수량 120".getBytes(StandardCharsets.UTF_8);
        byte[] forged = "발주서 #2026-1029 수량 920".getBytes(StandardCharsets.UTF_8);
        for (String[] a : new String[][] {{"Ed25519", "Ed25519", "Ed25519"}, {"ML-DSA-44", "ML-DSA", "ML-DSA-44"},
                {"ML-DSA-65", "ML-DSA", "ML-DSA-65"}, {"ML-DSA-87", "ML-DSA", "ML-DSA-87"}}) {
            KeyPair kp = KeyPairGenerator.getInstance(a[2]).generateKeyPair();
            byte[] s1 = sign(a[1], kp.getPrivate(), doc);
            byte[] s2 = sign(a[1], kp.getPrivate(), doc);
            System.out.printf("  %-9s 공개 키 %4d바이트, 서명 %4d바이트 | 원문 확인 %s, 숫자 바꾼 문서 %s | 두 번 서명이 같은가? %s%n",
                    a[0], kp.getPublic().getEncoded().length, s1.length, verify(a[1], kp.getPublic(), doc, s1),
                    verify(a[1], kp.getPublic(), forged, s1), Arrays.equals(s1, s2));
        }
        System.out.println();
    }

    static byte[] sign(String alg, PrivateKey k, byte[] data) throws Exception {
        Signature s = Signature.getInstance(alg);
        s.initSign(k);
        s.update(data);
        return s.sign();
    }

    static boolean verify(String alg, PublicKey k, byte[] data, byte[] sig) throws Exception {
        Signature s = Signature.getInstance(alg);
        s.initVerify(k);
        s.update(data);
        return s.verify(sig);
    }

    // ⑥ 속도
    static void speed() throws Exception {
        System.out.println("⑥ 속도(코어 하나, 한 번당 평균, 워밍업 뒤)");
        byte[] doc = new byte[256];
        RND.nextBytes(doc);
        for (int round = 0; round < 2; round++) {
            boolean print = round == 1;
            int n = print ? 2000 : 1000;
            kemSpeed("X25519", "DHKEM", n, print);
            kemSpeed("ML-KEM-768", "ML-KEM", n, print);
            sigSpeed("Ed25519", "Ed25519", doc, n, print);
            sigSpeed("ML-DSA-65", "ML-DSA", doc, n / 2, print);
        }
    }

    static void kemSpeed(String keyAlg, String kemAlg, int n, boolean print) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance(keyAlg);
        KEM kem = KEM.getInstance(kemAlg);
        long t0 = System.nanoTime();
        KeyPair kp = null;
        for (int i = 0; i < n; i++) kp = g.generateKeyPair();
        long t1 = System.nanoTime();
        KEM.Encapsulator enc = kem.newEncapsulator(kp.getPublic());
        KEM.Encapsulated e = null;
        for (int i = 0; i < n; i++) e = enc.encapsulate();
        long t2 = System.nanoTime();
        KEM.Decapsulator dec = kem.newDecapsulator(kp.getPrivate());
        for (int i = 0; i < n; i++) dec.decapsulate(e.encapsulation());
        long t3 = System.nanoTime();
        if (print) System.out.printf("  %-10s 키 생성 %7.1f µs, 캡슐 만들기 %7.1f µs, 캡슐 열기 %7.1f µs%n", keyAlg,
                (t1 - t0) / 1e3 / n, (t2 - t1) / 1e3 / n, (t3 - t2) / 1e3 / n);
    }

    static void sigSpeed(String keyAlg, String sigAlg, byte[] doc, int n, boolean print) throws Exception {
        KeyPair kp = KeyPairGenerator.getInstance(keyAlg).generateKeyPair();
        Signature s = Signature.getInstance(sigAlg);
        byte[] sig = null;
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            s.initSign(kp.getPrivate());
            s.update(doc);
            sig = s.sign();
        }
        long t1 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            s.initVerify(kp.getPublic());
            s.update(doc);
            if (!s.verify(sig)) throw new IllegalStateException();
        }
        long t2 = System.nanoTime();
        if (print) System.out.printf("  %-10s 서명 %13.1f µs, 확인 %15.1f µs%n", keyAlg, (t1 - t0) / 1e3 / n, (t2 - t1) / 1e3 / n);
    }

    static Cipher gcm(int mode, SecretKey key, byte[] iv) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key.getEncoded(), "AES"), new GCMParameterSpec(128, iv));
        return c;
    }
}
