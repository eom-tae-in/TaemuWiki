import java.text.Normalizer;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

public class Quiz {
    static byte[] pbkdf2(char[] pw, byte[] salt) throws Exception {
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(pw, salt, 1000, 256)).getEncoded();
    }

    public static void main(String[] args) throws Exception {
        char[] pw = "한강".toCharArray();
        PBEKeySpec spec = new PBEKeySpec(pw, new byte[16], 1000, 256);
        byte[] h1 = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        spec.clearPassword();
        try { spec.getPassword(); System.out.print("still "); } catch (IllegalStateException e) { System.out.print("cleared "); }
        System.out.println(pw[0] == '한');

        byte[] salt = new byte[16];
        byte[] h2 = pbkdf2("한강".toCharArray(), salt);
        salt[0] = 1;
        byte[] h3 = pbkdf2("한강".toCharArray(), salt);
        System.out.println(h1.length + " " + Arrays.equals(h1, h2) + " " + Arrays.equals(h1, h3));

        String nfd = Normalizer.normalize("한강", Normalizer.Form.NFD);
        System.out.println(nfd.length() + " " + nfd.equals("한강") + " " + Arrays.equals(pbkdf2(Normalizer.normalize(nfd, Normalizer.Form.NFC).toCharArray(), new byte[16]), h1));
    }
}
