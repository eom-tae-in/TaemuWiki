import java.util.HexFormat;

/** HexFormat (JDK 17): 16진수 변환 */
public class HexDemo {
    public static void main(String[] args) {
        byte[] hash = {0x1a, (byte) 0xff, 0x00, 0x42, (byte) 0xca, (byte) 0xfe};

        HexFormat hex = HexFormat.of();
        System.out.println("① toHexDigits: " + hex.formatHex(hash));
        System.out.println("② 대문자·구분자: " + HexFormat.ofDelimiter(":").withUpperCase().formatHex(hash));
        System.out.println("③ 접두사 0x: " + HexFormat.of().withPrefix("0x").withDelimiter(" ").formatHex(hash));

        byte[] back = hex.parseHex("1aff0042cafe");
        System.out.println("④ parseHex 원복 같음? " + java.util.Arrays.equals(hash, back));

        System.out.println("⑤ 한 바이트: " + hex.toHexDigits((byte) 255) + ", int: " + hex.toHexDigits(0xCAFE));

        // ⑥ 예전 방식(String.format)과 비교
        StringBuilder old = new StringBuilder();
        for (byte b : hash) old.append(String.format("%02x", b));
        System.out.println("⑥ 예전 String.format(\"%02x\") = " + old + " (HexFormat이 더 빠르고 짧음)");
    }
}
