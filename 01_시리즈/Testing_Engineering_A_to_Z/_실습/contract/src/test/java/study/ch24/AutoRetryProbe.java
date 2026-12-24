package study.ch24;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** 한 번 불렀는데 라이브러리가 몰래 두 번 보낼까요? 두 번째 요청을 받자마자 끊는 서버로 세어 봐요. */
public class AutoRetryProbe {
    public static void main(String[] args) throws Exception {
        for (String method : List.of("GET", "POST")) {
            try (var server = new CuttingServer(); var client = HttpClient.newHttpClient()) {
                var uri = URI.create("http://localhost:" + server.port());
                // #region call
                client.send(HttpRequest.newBuilder(uri).build(), BodyHandlers.ofString());      // 연결을 하나 만들어 둬요
                server.seen.clear();
                String told;
                try {
                    var request = HttpRequest.newBuilder(uri).method(method, HttpRequest.BodyPublishers.ofString("D1")).build();
                    told = "답 " + client.send(request, BodyHandlers.ofString()).statusCode();  // 우리는 한 번 불러요
                } catch (IOException e) { told = "예외 " + e.getMessage(); }
                System.out.printf("%s: 우리가 부른 횟수 1, 서버가 받은 횟수 %d, %s%n", method, server.seen.size(), told);
                // #endregion
            }
        }
    }

    /** 연결마다 첫 요청에는 답하고, 같은 연결의 둘째 요청은 읽자마자 끊어요. */
    static class CuttingServer implements AutoCloseable {
        final ServerSocket socket = new ServerSocket(0);
        final List<String> seen = new CopyOnWriteArrayList<>();
        CuttingServer() throws IOException {
            Thread.ofVirtual().start(() -> {
                while (!socket.isClosed()) try { Socket c = socket.accept(); Thread.ofVirtual().start(() -> serve(c)); } catch (IOException e) { return; }
            });
        }
        void serve(Socket c) {
            try (c) {
                var in = new BufferedInputStream(c.getInputStream());
                for (int n = 1; ; n++) {
                    String first = line(in), header; int length = 0;
                    if (first.isEmpty()) return;
                    while (!(header = line(in)).isEmpty()) if (header.toLowerCase().startsWith("content-length:")) length = Integer.parseInt(header.substring(15).trim());
                    in.readNBytes(length);
                    seen.add(first);
                    if (n == 2) return;
                    c.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\nok".getBytes());
                }
            } catch (IOException e) { /* 끊긴 연결 */ }
        }
        static String line(InputStream in) throws IOException {
            var s = new StringBuilder();
            for (int b; (b = in.read()) != -1 && b != '\n'; ) if (b != '\r') s.append((char) b);
            return s.toString();
        }
        int port() { return socket.getLocalPort(); }
        @Override public void close() throws IOException { socket.close(); }
    }
}
