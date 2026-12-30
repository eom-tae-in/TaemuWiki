import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 몇 초 동안만 통하는 TURN 이름과 비밀번호.  java Pass.java 몇초 이름 */
class Pass {
    static String[] issue(String user, long seconds, String secret) throws Exception {
        String name = (System.currentTimeMillis() / 1000 + seconds) + ":" + user;     // 만료 시각:이름
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(secret.getBytes(), "HmacSHA1"));
        return new String[] { name, Base64.getEncoder().encodeToString(mac.doFinal(name.getBytes())) };
    }
    public static void main(String[] a) throws Exception {
        System.out.println(String.join(" ", issue(a[1], Long.parseLong(a[0]), "lab-secret")));
    }
}
