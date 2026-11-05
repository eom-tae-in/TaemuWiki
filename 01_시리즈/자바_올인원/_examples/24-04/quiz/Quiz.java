import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        SecretKey k = new SecretKeySpec(new byte[16], "AES");                  // 실습용 고정 키(실전에서는 절대 금지)
        Cipher ecb = Cipher.getInstance("AES");
        ecb.init(Cipher.ENCRYPT_MODE, k);
        byte[] c = ecb.doFinal(new byte[32]);
        System.out.println(c.length + " " + Arrays.equals(c, 0, 16, c, 16, 32));

        GCMParameterSpec spec = new GCMParameterSpec(128, new byte[12]);
        Cipher gcm = Cipher.getInstance("AES/GCM/NoPadding");
        gcm.init(Cipher.ENCRYPT_MODE, k, spec);
        byte[] g = gcm.doFinal(new byte[32]);
        System.out.print(g.length + " ");
        try { gcm.init(Cipher.ENCRYPT_MODE, k, spec); System.out.println("again"); }
        catch (InvalidAlgorithmParameterException e) { System.out.println("reuse"); }

        g[g.length - 1] ^= 1;
        Cipher dec = Cipher.getInstance("AES/GCM/NoPadding");
        dec.init(Cipher.DECRYPT_MODE, k, spec);
        try { dec.doFinal(g); System.out.print("ok "); } catch (AEADBadTagException e) { System.out.print("tag "); }
        System.out.println(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(new byte[0]), 0, 4) + " " + Base64.getEncoder().encodeToString(new byte[4]).length());
    }
}
