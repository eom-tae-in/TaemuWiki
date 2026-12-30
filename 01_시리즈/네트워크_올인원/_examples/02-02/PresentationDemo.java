import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.zip.GZIPOutputStream;

/** 02-02: OSI가 표현 계층의 일로 본 문자 표현과 압축을, 실제로는 애플리케이션 코드가 해요. */
public class PresentationDemo {
    public static void main(String[] args) throws IOException {
        String text = "강남역";
        for (Charset cs : new Charset[]{StandardCharsets.UTF_8, StandardCharsets.UTF_16BE, Charset.forName("EUC-KR")}) {
            byte[] bytes = text.getBytes(cs);
            System.out.printf("%-9s %2d바이트  %s%n", cs, bytes.length, HexFormat.ofDelimiter(" ").formatHex(bytes));
        }
        System.out.println("보낸 쪽 EUC-KR, 받는 쪽 UTF-8로 읽으면: "
                + new String(text.getBytes("EUC-KR"), StandardCharsets.UTF_8));

        String json = "{\"id\":1,\"name\":\"강남역 1번 출구\",\"status\":\"AVAILABLE\"},".repeat(200);
        byte[] raw = json.getBytes(StandardCharsets.UTF_8);
        var out = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(out)) { gzip.write(raw); }
        System.out.printf("압축: %,d바이트 -> %,d바이트%n", raw.length, out.size());
    }
}
