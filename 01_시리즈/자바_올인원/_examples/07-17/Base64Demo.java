import java.util.Base64;
import java.nio.charset.StandardCharsets;

/** Base64: 바이트를 ASCII 텍스트로 (암호화 아님!) */
public class Base64Demo {
    public static void main(String[] args) {
        byte[] data = "안녕 Java! 🎉".getBytes(StandardCharsets.UTF_8);

        String basic = Base64.getEncoder().encodeToString(data);
        String url = Base64.getUrlEncoder().withoutPadding().encodeToString(data);
        System.out.println("① 원본 " + data.length + "바이트");
        System.out.println("   기본      : " + basic + "  (+ / = 사용)");
        System.out.println("   URL-safe  : " + url + "  (- _ 사용, 패딩 없음)");

        byte[] back = Base64.getDecoder().decode(basic);
        System.out.println("② 디코드 원복: " + new String(back, StandardCharsets.UTF_8));

        // ③ Base64는 암호화가 아니라 '인코딩'이에요 — 누구나 디코드할 수 있어요
        String fakeSecret = Base64.getEncoder().encodeToString("password123".getBytes());
        System.out.println("③ \"password123\" Base64 = " + fakeSecret + " → 디코드 = " + new String(Base64.getDecoder().decode(fakeSecret)));

        // ④ 크기: 3바이트 → 4글자 (약 33% 증가)
        System.out.println("④ 100바이트 → " + Base64.getEncoder().encodeToString(new byte[100]).length() + "글자 (약 4/3배)");

        // ⑤ MIME 인코더는 76자마다 줄바꿈
        String mime = Base64.getMimeEncoder().encodeToString(new byte[60]);
        System.out.println("⑤ MIME 인코더: " + mime.lines().count() + "줄");
    }
}
