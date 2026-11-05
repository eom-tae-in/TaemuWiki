import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Arrays;
import javax.crypto.KDF;
import javax.crypto.KEM;
import javax.crypto.SecretKey;
import javax.crypto.spec.HKDFParameterSpec;

public class Quiz {
    public static void main(String[] args) throws Exception {
        KeyPair kp = KeyPairGenerator.getInstance("ML-KEM-768").generateKeyPair();
        KEM kem = KEM.getInstance("ML-KEM");
        KEM.Encapsulated e = kem.newEncapsulator(kp.getPublic()).encapsulate();
        byte[] bad = e.encapsulation().clone();
        bad[0] ^= 1;
        SecretKey k1 = kem.newDecapsulator(kp.getPrivate()).decapsulate(e.encapsulation());
        SecretKey k2 = kem.newDecapsulator(kp.getPrivate()).decapsulate(bad);
        System.out.println(e.encapsulation().length + " " + Arrays.equals(e.key().getEncoded(), k1.getEncoded()) + " "
                + Arrays.equals(k1.getEncoded(), k2.getEncoded()));

        KDF hkdf = KDF.getInstance("HKDF-SHA256");
        byte[] a = hkdf.deriveData(HKDFParameterSpec.ofExtract().addIKM(k1).thenExpand("enc".getBytes(), 16));
        byte[] b = hkdf.deriveData(HKDFParameterSpec.ofExtract().addIKM(k1).thenExpand("mac".getBytes(), 16));
        byte[] c = hkdf.deriveData(HKDFParameterSpec.ofExtract().addIKM(k1).thenExpand("enc".getBytes(), 16));
        System.out.println(a.length + " " + Arrays.equals(a, b) + " " + Arrays.equals(a, c));

        KeyPair ed = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        KeyPair ml = KeyPairGenerator.getInstance("ML-DSA-65").generateKeyPair();
        System.out.println(same("Ed25519", ed) + " " + same("ML-DSA", ml));
    }

    static boolean same(String alg, KeyPair kp) throws Exception {
        byte[][] sig = new byte[2][];
        for (int i = 0; i < 2; i++) {
            Signature s = Signature.getInstance(alg);
            s.initSign(kp.getPrivate());
            s.update("발주서".getBytes());
            sig[i] = s.sign();
        }
        return Arrays.equals(sig[0], sig[1]);
    }
}
