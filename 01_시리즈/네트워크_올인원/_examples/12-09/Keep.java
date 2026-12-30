import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

/** 연결 하나로 요청을 몇 개나 받았는지 말해 주는 작은 HTTP/1.1 서버예요. */
public class Keep {
    static final AtomicInteger made = new AtomicInteger();                    // 지금까지 맺은 연결 수

    public static void main(String[] args) throws Exception {
        try (var server = new ServerSocket(8080)) {
            while (true) {
                Socket s = server.accept();
                Thread.ofVirtual().start(() -> { try (s) { serve(s, made.incrementAndGet()); } catch (Exception e) { /* 끊긴 연결 */ } });
            }
        }
    }

    static void serve(Socket s, int id) throws Exception {
        var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1));
        for (int nth = 1; ; nth++) {
            String first = in.readLine();
            if (first == null) return;                                        // 손님이 닫았어요
            if (nth > 1 && first.contains("/closing")) return;                // 놀던 연결을 닫는 순간에 요청이 온 척해요
            int length = 0;
            for (String h; !(h = in.readLine()).isEmpty(); )
                if (h.toLowerCase().startsWith("content-length:")) length = Integer.parseInt(h.substring(15).trim());
            in.skip(length);
            var ms = first.replaceAll(".*[?&]ms=(\\d+).*", "$1");
            if (ms.matches("\\d+")) Thread.sleep(Long.parseLong(ms));
            String body = first.split(" ")[1] + ": 연결 " + id + "의 " + nth + "번째 요청\n";
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            if (first.contains("/cut")) {                                     // 100바이트라고 하고 5바이트만 주고 끊어요 (12-11)
                s.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\nhalf\n".getBytes(StandardCharsets.UTF_8));
                return;
            }
            s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: "
                    + b.length + "\r\n\r\n" + body).getBytes(StandardCharsets.UTF_8));
        }
    }
}
