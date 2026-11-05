import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import javax.crypto.Cipher;

/** ⓪ 이 JDK에 무엇이 있나 — 문자열 이름으로만 찾아서 JDK 21에서도 컴파일·실행돼요. */
public class Avail {
    public static void main(String[] args) {
        System.out.println("⓪ JDK " + Runtime.version().feature() + "에 있나?");
        List<String> out = new ArrayList<>();
        out.add(check("KEM API(javax.crypto.KEM)", () -> Class.forName("javax.crypto.KEM")));
        out.add(check("KEM DHKEM", () -> Class.forName("javax.crypto.KEM").getMethod("getInstance", String.class)
                .invoke(null, "DHKEM")));
        out.add(check("KDF API(javax.crypto.KDF)", () -> Class.forName("javax.crypto.KDF")));
        out.add(check("ML-KEM-768 키 생성", () -> KeyPairGenerator.getInstance("ML-KEM-768")));
        out.add(check("ML-DSA-65 서명", () -> {
            KeyPairGenerator.getInstance("ML-DSA-65");
            return Signature.getInstance("ML-DSA");
        }));
        out.add(check("PEM API(PEMEncoder, 프리뷰)", () -> Class.forName("java.security.PEMEncoder")));
        out.add(check("HPKE(Cipher \"HPKE\")", () -> Cipher.getInstance("HPKE")));
        for (String s : out) System.out.println("  " + s);
    }

    static String check(String name, Callable<?> c) {
        try {
            c.call();
            return name + ": 있음";
        } catch (Throwable t) {
            Throwable r = t.getCause() != null && t instanceof java.lang.reflect.InvocationTargetException ? t.getCause() : t;
            return name + ": 없음 (" + r.getClass().getSimpleName() + ")";
        }
    }
}
