import java.io.*;
import java.net.*;
import java.util.*;

/** 길 가운데에 앉아 오가는 바이트를 읽고 고쳐 보는 프로그램. 격리된 실습망에서만 써요.
 *  80번: http를 전달하며 엿보고 2000을 9000으로 고쳐요.  443번: https를 전달하며 엿봐요.
 *  444번: https의 응답이 든 레코드에서 비트 하나를 뒤집어요. */
public class Mid {
    static final String WEB = "172.28.69.20";

    public static void main(String[] args) throws Exception {
        listen(80, 80, 0); listen(443, 443, 0); listen(444, 443, 1);
        System.out.println("준비됨");
    }

    static void listen(int from, int to, int flip) throws IOException {
        var server = new ServerSocket(from);
        Thread.ofPlatform().start(() -> {
            while (true) try {
                Socket in = server.accept(), out = new Socket(WEB, to);
                int[] asked = {0};                                   // 손님이 보낸 암호 레코드 수
                Thread.ofVirtual().start(() -> copy(in, out, from, true, asked, flip));
                Thread.ofVirtual().start(() -> copy(out, in, from, false, asked, flip));
            } catch (IOException e) { System.out.println(e); }
        });
    }

    static void copy(Socket a, Socket b, int port, boolean fromClient, int[] asked, int flip) {
        String who = fromClient ? "손님" : "서버";
        try (a; b) {
            var in = new DataInputStream(a.getInputStream());
            var out = b.getOutputStream();
            if (port == 80) {
                byte[] buf = new byte[16384];
                for (int n; (n = in.read(buf)) > 0; ) {
                    String text = new String(buf, 0, n, "UTF-8");
                    System.out.println(who + " | " + text.strip().replace("\r\n", "\n     | "));
                    if (!fromClient) text = text.replace("2000", "9000");       // 고쳐도 아무도 몰라요
                    out.write(text.getBytes("UTF-8"));
                }
                return;
            }
            while (true) {                                           // TLS 레코드: 종류 1, 버전 2, 길이 2바이트
                byte[] head = in.readNBytes(5);
                if (head.length < 5) return;
                byte[] body = in.readNBytes((head[3] & 255) << 8 | head[4] & 255);
                if (fromClient && head[0] == 23) asked[0]++;
                boolean hit = flip > 0 && !fromClient && head[0] == 23 && asked[0] >= 2
                        && body.length < 250;                        // 세션 티켓(298바이트)은 건너뛰고 응답만
                if (hit) body[body.length / 2] ^= 1;
                var hex = HexFormat.ofDelimiter(" ");
                System.out.println(who + " | " + hex.formatHex(head) + " | " + hex.formatHex(body, 0, Math.min(8, body.length))
                        + " … " + body.length + "바이트" + (hit ? "  <- 비트 하나를 뒤집음" : ""));
                out.write(head); out.write(body);
            }
        } catch (IOException e) { /* 한쪽이 끊으면 다른 쪽도 닫아요 */ }
    }
}
