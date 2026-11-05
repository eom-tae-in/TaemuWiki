import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.HexFormat;

public class Quiz {
    static String varint(long v) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        while ((v & ~0x7FL) != 0) { o.write((int) ((v & 0x7F) | 0x80)); v >>>= 7; }
        o.write((int) v);
        return HexFormat.ofDelimiter(" ").formatHex(o.toByteArray());
    }

    static long zigzag(long n) { return (n << 1) ^ (n >> 63); }

    public static void main(String[] args) {
        System.out.println(varint(127) + " | " + varint(128) + " | " + varint(16384));
        System.out.println(varint(zigzag(-2)) + " " + varint(zigzag(2)) + " | " + varint((6 << 3) | 2) + " | " + varint((16 << 3) | 0));
        System.out.println((long) (double) 9007199254740993L + " " + (0.1 + 0.2) + " " + new BigDecimal("0.1").add(new BigDecimal("0.2")));
    }
}
