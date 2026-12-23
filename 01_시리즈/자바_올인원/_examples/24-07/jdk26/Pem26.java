import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PEM;
import java.security.PEMDecoder;
import java.security.PEMEncoder;
import java.security.PrivateKey;
import java.security.PublicKey;

/** ⑨ PEM API 2차(26)·3차(27) 프리뷰: java --enable-preview --source 26 Pem26.java (27이면 --source 27) */
public class Pem26 {
    public static void main(String[] args) throws Exception {
        KeyPair kp = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String pub = PEMEncoder.of().encodeToString(kp.getPublic());
        String all = PEMEncoder.of().encodeToString(kp);
        PublicKey back = PEMDecoder.of().decode(pub, PublicKey.class);
        String locked = PEMEncoder.of().withEncryption("tiger7-lab".toCharArray()).encodeToString(kp.getPrivate());
        PrivateKey pk = PEMDecoder.of().withDecryption("tiger7-lab".toCharArray()).decode(locked, PrivateKey.class);
        var other = PEMDecoder.of().decode("-----BEGIN LAB NOTE-----\nSGVsbG8sIGZhY3Rvcnk=\n-----END LAB NOTE-----\n");
        System.out.println("  JDK " + Runtime.version().feature() + " → 공개 키 되읽기 " + back.equals(kp.getPublic()) + ", 암호화한 개인 키 되읽기 " + java.util.Arrays.equals(pk.getEncoded(), kp.getPrivate().getEncoded())
                + ", 줄바꿈 \\r\\n? " + pub.contains("\r\n") + ", 키 쌍을 통째로 → " + all.lines().filter(l -> l.startsWith("-----BEGIN")).toList()
                + ", 모르는 종류 → " + other.getClass().getSimpleName() + "(" + ((PEM) other).type() + ", " + new String(((PEM) other).decode()) + ")");
    }
}
