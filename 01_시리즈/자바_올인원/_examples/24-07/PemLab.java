import java.nio.file.Path;
import java.security.DEREncodable;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PEMDecoder;
import java.security.PEMEncoder;
import java.security.PEMRecord;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;

/**
 * ⑦ PEM API — JDK 25에서는 프리뷰라서 이렇게 실행해요:
 *   java --enable-preview --source 25 PemLab.java
 * (JDK 26에서 PEMRecord가 PEM으로 이름이 바뀌는 등 API가 아직 바뀌고 있어요.)
 */
public class PemLab {
    public static void main(String[] args) throws Exception {
        System.out.println("⑦ PEM 인코딩(프리뷰) — 키·인증서 ↔ 글자");
        KeyPair kp = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        PEMEncoder enc = PEMEncoder.of();
        PEMDecoder dec = PEMDecoder.of();

        String pub = enc.encodeToString(kp.getPublic());
        System.out.println(indent(pub));
        PublicKey back = dec.decode(pub, PublicKey.class);
        System.out.println("  되읽은 공개 키가 같은가? " + back.equals(kp.getPublic()) + " (" + back.getAlgorithm() + ")");

        String oldWay = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(kp.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
        System.out.println("  손으로 만든 PEM(Base64 64글자 줄 + 머리줄)과 그대로 같은가? " + oldWay.strip().equals(pub.strip())
                + " | 줄바꿈이 \\r\\n인가? " + pub.contains("\r\n") + " | 줄바꿈만 맞추면 같은가? "
                + oldWay.strip().equals(pub.replace("\r\n", "\n").strip()));

        String priv = enc.withEncryption("tiger7-lab".toCharArray()).encodeToString(kp.getPrivate());
        System.out.println("  비밀번호로 감싼 개인 키: 첫 줄 " + priv.lines().findFirst().orElse("") + ", " + priv.length() + "글자");
        PrivateKey pk = dec.withDecryption("tiger7-lab".toCharArray()).decode(priv, PrivateKey.class);
        System.out.println("  맞는 비밀번호로 되읽기 → 같은 키? " + Arrays.equals(pk.getEncoded(), kp.getPrivate().getEncoded()));
        try {
            dec.withDecryption("wrong".toCharArray()).decode(priv, PrivateKey.class);
            System.out.println("  틀린 비밀번호 → 성공?!");
        } catch (Exception e) {
            System.out.println("  틀린 비밀번호 → " + e.getClass().getSimpleName());
        }
        DEREncodable unknown = dec.decode(priv);
        System.out.println("  비밀번호 없이 decode(글자)만 → " + unknown.getClass().getSimpleName() + " (복호화하지 않고 돌려줘요)");

        KeyStore cacerts = KeyStore.getInstance(
                Path.of(System.getProperty("java.home"), "lib", "security", "cacerts").toFile(), "changeit".toCharArray());
        String alias = Collections.list(cacerts.aliases()).stream().sorted().findFirst().orElseThrow();
        X509Certificate cert = (X509Certificate) cacerts.getCertificate(alias);
        String certPem = enc.encodeToString(cert);
        X509Certificate certBack = dec.decode(certPem, X509Certificate.class);
        System.out.println("  인증서(cacerts의 첫 항목) → 첫 줄 " + certPem.lines().findFirst().orElse("") + ", 되읽어 같은가? "
                + certBack.equals(cert));

        String other = "-----BEGIN LAB NOTE-----\nSGVsbG8sIGZhY3Rvcnk=\n-----END LAB NOTE-----\n";
        DEREncodable r = dec.decode(other);
        if (r instanceof PEMRecord rec) {
            System.out.println("  모르는 종류 'LAB NOTE' → PEMRecord(type=" + rec.type() + ", 내용 "
                    + new String(Base64.getDecoder().decode(rec.content())) + ")");
        }
        try {
            dec.decode(pub, PrivateKey.class);
        } catch (Exception e) {
            System.out.println("  공개 키 PEM을 PrivateKey로 읽기 → " + e.getClass().getSimpleName());
        }
        KeyPair ml = KeyPairGenerator.getInstance("ML-DSA-65").generateKeyPair();
        System.out.println("  ML-DSA-65 공개 키 PEM: " + enc.encodeToString(ml.getPublic()).lines().count() + "줄 (Ed25519는 "
                + pub.lines().count() + "줄)");
    }

    static String indent(String s) {
        return s.strip().lines().map(l -> "  | " + l).reduce((a, b) -> a + "\n" + b).orElse("");
    }
}
