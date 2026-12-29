import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HexFormat;

/** 같은 문자열을 세 가지 자로 재고, 바이트를 그대로 들여다본다. */
public class TextBytes {
    static void row(String label, String s) {
        byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
        System.out.printf("%-14s char %2d  코드 포인트 %2d  UTF-8 %2d바이트  %s%n",
                label, s.length(), s.codePointCount(0, s.length()), utf8.length,
                HexFormat.ofDelimiter(" ").formatHex(utf8));
    }

    public static void main(String[] args) {
        row("B17", "B17");
        row("비17", "비17");
        row("é (한 글자)", "\u00e9");
        row("é (e+악센트)", "e\u0301");
        row("자전거 그림", "\uD83D\uDEB2");
        row("요청 본문", "{\"bike_id\":\"B17\"}");

        String nfc = "\u00e9", nfd = "e\u0301";
        System.out.println("두 é가 equals인가: " + nfc.equals(nfd)
                + ", NFC로 맞춘 뒤: " + nfc.equals(Normalizer.normalize(nfd, Normalizer.Form.NFC)));

        byte[] utf8 = "비17".getBytes(StandardCharsets.UTF_8);
        System.out.println("UTF-8 바이트를 ISO-8859-1로 읽으면: " + new String(utf8, StandardCharsets.ISO_8859_1).replaceAll("\\p{Cntrl}", "·"));
        System.out.println("앞 2바이트만 받아 UTF-8로 읽으면  : " + new String(utf8, 0, 2, StandardCharsets.UTF_8));
    }
}
