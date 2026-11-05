import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/**
 * 01-06 실습 2 — 글자가 깨지는 이유: 쓸 때와 읽을 때 규칙이 다르면
 * 실행: java Mojibake.java
 */
public class Mojibake {
    public static void main(String[] args) {
        String text = "한글";
        Charset ms949 = Charset.forName("MS949");
        HexFormat hex = HexFormat.ofDelimiter(" ");

        byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        byte[] euc = text.getBytes(ms949);
        System.out.println("① \"한글\" UTF-8 바이트 = " + hex.formatHex(utf8));
        System.out.println("   \"한글\" MS949 바이트 = " + hex.formatHex(euc));

        // ② UTF-8로 쓴 걸 MS949로 읽으면 / MS949로 쓴 걸 UTF-8로 읽으면
        System.out.println("② UTF-8 → MS949로 읽기   = " + new String(utf8, ms949));
        System.out.println("   MS949 → UTF-8로 읽기   = " + new String(euc, StandardCharsets.UTF_8));
        System.out.println("   UTF-8 → ISO-8859-1로 읽기 = " + new String(utf8, StandardCharsets.ISO_8859_1));

        // ③ 한 번 깨진 글자(�)는 되돌릴 수 없어요
        String broken = new String(euc, StandardCharsets.UTF_8);
        System.out.println("③ 깨진 문자열을 다시 MS949로 바꾸면 = " + hex.formatHex(broken.getBytes(ms949))
                + "  (원래: " + hex.formatHex(euc) + ")");

        // ④ BOM: 파일 맨 앞의 보이지 않는 표시
        byte[] withBom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'i', 'd'};
        String s = new String(withBom, StandardCharsets.UTF_8);
        System.out.println("④ BOM이 붙은 \"id\": length=" + s.length() + ", equals(\"id\")=" + s.equals("id")
                + ", 첫 글자=U+" + String.format("%04X", (int) s.charAt(0)));
    }
}
