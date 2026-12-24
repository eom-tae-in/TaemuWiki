import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.spec.HPKEParameterSpec;

/** ⑧ HPKE(RFC 9180) — JDK 26 이상. KEM + KDF + AEAD를 Cipher 하나로: java HpkeLab.java */
public class HpkeLab {
    static final byte[] INFO = "order-service v1".getBytes(UTF_8);

    public static void main(String[] args) throws Exception {
        System.out.println("⑧ HPKE — 받는 사람 공개 키 하나로 메시지 보내기 (JDK " + Runtime.version().feature() + ")");
        KeyPair bob = KeyPairGenerator.getInstance("X25519").generateKeyPair();
        HPKEParameterSpec x = HPKEParameterSpec.of(HPKEParameterSpec.KEM_DHKEM_X25519_HKDF_SHA256, HPKEParameterSpec.KDF_HKDF_SHA256, HPKEParameterSpec.AEAD_AES_128_GCM).withInfo(INFO);
        byte[] msg = "주문 #1024: 문진 3개".getBytes(UTF_8);

        Cipher s = Cipher.getInstance("HPKE");
        s.init(Cipher.ENCRYPT_MODE, bob.getPublic(), x);
        byte[] enc = s.getIV();
        s.updateAAD("order=1024".getBytes(UTF_8));
        byte[] ct = s.doFinal(msg);
        System.out.println("  보내는 것: 캡슐 " + enc.length + "바이트(getIV) + 암호문 " + ct.length + "바이트 (원문 " + msg.length + "바이트 + 인증 태그 16)");
        System.out.println("  받는 쪽 → " + open(bob, x, enc, ct, "order=1024", INFO));
        System.out.println("  info를 'order-service v2'로 → " + open(bob, x, enc, ct, "order=1024", "order-service v2".getBytes(UTF_8)));
        System.out.println("  AAD를 'order=9999'로 → " + open(bob, x, enc, ct, "order=9999", INFO));
        byte[] bad = enc.clone();
        bad[0] ^= 1;
        System.out.println("  캡슐 1비트 변조 → " + open(bob, x, bad, ct, "order=1024", INFO));
        System.out.println("  다른 사람의 개인 키로 → " + open(KeyPairGenerator.getInstance("X25519").generateKeyPair(), x, enc, ct, "order=1024", INFO));

        Cipher s2 = Cipher.getInstance("HPKE");
        s2.init(Cipher.ENCRYPT_MODE, bob.getPublic(), x);
        System.out.println("  같은 공개 키로 다시 시작 → 캡슐이 같은가? " + Arrays.equals(enc, s2.getIV()));
        byte[] c1 = s2.doFinal(msg), c2 = s2.doFinal(msg);
        Cipher r2 = Cipher.getInstance("HPKE");
        r2.init(Cipher.DECRYPT_MODE, bob.getPrivate(), x.withEncapsulation(s2.getIV()));
        String m1 = new String(r2.doFinal(c1), UTF_8), m2 = new String(r2.doFinal(c2), UTF_8);
        System.out.println("  캡슐 하나로 메시지 두 개 → 암호문이 같은가? " + Arrays.equals(c1, c2) + ", 순서대로 풀기 " + (m1.equals(m2) ? "둘 다 성공" : "?"));
        Cipher r3 = Cipher.getInstance("HPKE");
        r3.init(Cipher.DECRYPT_MODE, bob.getPrivate(), x.withEncapsulation(s2.getIV()));
        String skip;
        try { r3.doFinal(c2); skip = "성공?!"; } catch (Exception e) { skip = e.getClass().getSimpleName(); }
        System.out.println("  첫 메시지를 건너뛰고 둘째부터 풀기 → " + skip + " (순번이 논스예요)");

        KeyPairGenerator ec = KeyPairGenerator.getInstance("EC");
        ec.initialize(new ECGenParameterSpec("secp256r1"));
        size("P-256 + AES-256-GCM", ec.generateKeyPair().getPublic(), HPKEParameterSpec.of(HPKEParameterSpec.KEM_DHKEM_P_256_HKDF_SHA256, HPKEParameterSpec.KDF_HKDF_SHA256, HPKEParameterSpec.AEAD_AES_256_GCM), msg);
        size("X448 + ChaCha20-Poly1305", KeyPairGenerator.getInstance("X448").generateKeyPair().getPublic(), HPKEParameterSpec.of(HPKEParameterSpec.KEM_DHKEM_X448_HKDF_SHA512, HPKEParameterSpec.KDF_HKDF_SHA512, HPKEParameterSpec.AEAD_CHACHA20_POLY1305), msg);
        try {
            Cipher d = Cipher.getInstance("HPKE");
            d.init(Cipher.ENCRYPT_MODE, KeyPairGenerator.getInstance("ML-KEM-768").generateKeyPair().getPublic(),
                    HPKEParameterSpec.of(0x0041, HPKEParameterSpec.KDF_HKDF_SHA256, HPKEParameterSpec.AEAD_AES_128_GCM));   // 0x0041 = IANA에 등록된 ML-KEM-768
            System.out.println("  받는 키가 ML-KEM-768이면 → 됨, 캡슐 " + d.getIV().length + "바이트");
        } catch (Exception e) {
            System.out.println("  받는 키가 ML-KEM-768이면 → " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        rfcVector();
    }

    static String open(KeyPair me, HPKEParameterSpec spec, byte[] enc, byte[] ct, String aad, byte[] info) {
        try {
            Cipher r = Cipher.getInstance("HPKE");
            r.init(Cipher.DECRYPT_MODE, me.getPrivate(), spec.withInfo(info).withEncapsulation(enc));
            r.updateAAD(aad.getBytes(UTF_8));
            return new String(r.doFinal(ct), UTF_8);
        } catch (Exception e) {
            return e.getClass().getSimpleName();
        }
    }

    static void size(String name, PublicKey pub, HPKEParameterSpec spec, byte[] msg) throws Exception {
        Cipher c = Cipher.getInstance("HPKE");
        c.init(Cipher.ENCRYPT_MODE, pub, spec);
        System.out.println("  " + name + " → 캡슐 " + c.getIV().length + "바이트, 암호문 " + c.doFinal(msg).length + "바이트");
    }

    /** RFC 9180 부록 A.1.1의 첫 시험 벡터(X25519, HKDF-SHA256, AES-128-GCM)를 받는 쪽으로 풀어요. */
    static void rfcVector() throws Exception {
        HexFormat h = HexFormat.of();
        byte[] skR = h.parseHex("4612c550263fc8ad58375df3f557aac531d26850903e55a9f23f21d8534e8ac8");
        var priv = java.security.KeyFactory.getInstance("X25519").generatePrivate(new java.security.spec.XECPrivateKeySpec(java.security.spec.NamedParameterSpec.X25519, skR));
        byte[] enc = h.parseHex("37fda3567bdbd628e88668c3c8d7e97d1d1253b6d4ea6d44c150f741f1bf4431");
        byte[] ct = h.parseHex("f938558b5d72f1a23810b4be2ab4f84331acc02fc97babc53a52ae8218a355a96d8770ac83d07bea87e13c512a");
        HPKEParameterSpec p = HPKEParameterSpec.of(HPKEParameterSpec.KEM_DHKEM_X25519_HKDF_SHA256, HPKEParameterSpec.KDF_HKDF_SHA256, HPKEParameterSpec.AEAD_AES_128_GCM)
                .withInfo(h.parseHex("4f6465206f6e2061204772656369616e2055726e")).withEncapsulation(enc);
        Cipher r = Cipher.getInstance("HPKE");
        r.init(Cipher.DECRYPT_MODE, priv, p);
        r.updateAAD(h.parseHex("436f756e742d30"));
        System.out.println("  RFC 9180 부록 A.1.1 첫 벡터 → \"" + new String(r.doFinal(ct), UTF_8) + "\"");
    }
}
