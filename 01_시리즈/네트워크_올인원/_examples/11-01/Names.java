import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** java Names.java url <주소>      주소를 조각으로 나눠요
 *  java Names.java wire <이름>     이름이 DNS 메시지에 담기는 바이트를 보여 줘요
 *  java Names.java query <값>      검색어를 주소에 넣는 두 가지 방법을 견줘요 */
public class Names {
    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "url" -> url(args[1]);
            case "wire" -> wire(args[1]);
            case "query" -> query(args[1]);
        }
    }

    static void url(String text) {
        URI u = URI.create(text);
        System.out.println("스킴     " + u.getScheme());
        System.out.println("사용자   " + u.getUserInfo());
        System.out.println("호스트   " + u.getHost());
        System.out.println("포트     " + u.getPort());
        System.out.println("경로     " + u.getPath());
        System.out.println("쿼리     " + u.getQuery());
        System.out.println("프래그먼트 " + u.getFragment());
    }

    static void wire(String name) throws IOException {
        String ascii = IDN.toASCII(name);                 // 한글은 xn--로 바꿔요
        var out = new ByteArrayOutputStream();
        for (String label : ascii.split("\\.")) {
            byte[] b = label.getBytes(StandardCharsets.US_ASCII);
            if (b.length < 1 || b.length > 63)
                throw new IllegalArgumentException("라벨은 1~63바이트여야 해요: " + b.length);
            out.write(b.length);                          // 글자 수
            out.write(b);                                 // 글자
        }
        out.write(0);                                     // 루트: 길이 0
        if (out.size() > 255) throw new IllegalArgumentException("이름이 너무 길어요: " + out.size());
        System.out.println("이름   " + ascii);
        System.out.println("바이트 " + HexFormat.ofDelimiter(" ").formatHex(out.toByteArray()));
        System.out.println("길이   " + out.size());
    }

    static void query(String value) {
        String base = "https://api.example.com/bikes?q=";
        String raw = base + value + "&page=1";
        String safe = base + URLEncoder.encode(value, StandardCharsets.UTF_8) + "&page=1";
        for (String s : new String[] {raw, safe}) {
            System.out.println(s);
            try {
                System.out.println("  서버가 읽는 쿼리: " + URI.create(s).getRawQuery());
            } catch (IllegalArgumentException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }
}
