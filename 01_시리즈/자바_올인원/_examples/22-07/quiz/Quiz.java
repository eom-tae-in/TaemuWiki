import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;

public class Quiz {
    static String head(int opcode, int length) {
        ByteArrayOutputStream f = new ByteArrayOutputStream();
        f.write(0x80 | opcode);                                  // FIN + opcode
        if (length < 126) f.write(length);
        else if (length < 65536) { f.write(126); f.write(length >> 8); f.write(length); }
        else { f.write(127); for (int i = 7; i >= 0; i--) f.write((int) ((long) length >> (8 * i))); }
        return HexFormat.ofDelimiter(" ").formatHex(f.toByteArray());
    }

    public static void main(String[] args) throws Exception {
        System.out.println(head(1, 2) + " | " + head(1, 200) + " | " + head(2, 70000));

        byte[] close = { (byte) 0x88, 0x02, 0x03, (byte) 0xE8 };
        System.out.println((close[0] & 0x0F) + " " + (close[1] & 0x7F) + " " + (((close[2] & 0xFF) << 8) | (close[3] & 0xFF)));

        String key = "dGhlIHNhbXBsZSBub25jZQ==";
        byte[] sha1 = MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII));
        String accept = Base64.getEncoder().encodeToString(sha1);
        System.out.println(sha1.length + " " + accept.length() + " " + accept);
    }
}
