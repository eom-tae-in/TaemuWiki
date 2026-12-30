import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** 받은 요청을 해석하지 않고 글자 그대로 되돌려 줘요. 앞의 프록시가 무엇을 바꿨는지 볼 수 있어요. */
public class Raw {
    public static void main(String[] args) throws Exception {
        try (var server = new ServerSocket(8080)) {
            while (true) {
                Socket s = server.accept();
                Thread.ofVirtual().start(() -> { try (s) { serve(s); } catch (IOException e) { System.out.println(e); } });
            }
        }
    }

    static void serve(Socket s) throws IOException {
        s.setSoTimeout(300);                                       // 0.3초 동안 더 오지 않으면 요청이 끝났다고 봐요
        var in = new ByteArrayOutputStream();
        try {
            byte[] buf = new byte[8192];
            for (int n; (n = s.getInputStream().read(buf)) > 0; ) in.write(buf, 0, n);
        } catch (SocketTimeoutException done) { /* 다 받았어요 */ }
        String shown = in.toString(StandardCharsets.UTF_8).replace("\r", "\\r").replace("\n", "\\n\n");
        byte[] body = (shown + "\n").getBytes(StandardCharsets.UTF_8);
        var out = s.getOutputStream();
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + body.length
                + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        out.write(body);
    }
}
