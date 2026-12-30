import java.io.*;
import java.net.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** 02-01: 위 계층(HTTP)의 코드는 그대로 두고 아래 계층만 세 가지로 바꿔요. */
public class SameHttpDifferentTransport {

    // ── 위 계층: HTTP. 바이트가 오가는 통로만 알고, 그 통로가 무엇인지는 몰라요 ──
    static void serve(InputStream in, OutputStream out) throws IOException {
        var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII));
        String requestLine = reader.readLine();
        for (String h; (h = reader.readLine()) != null && !h.isEmpty(); ) { /* 헤더는 읽고 버려요 */ }
        String body = "GET /bikes/123 HTTP/1.1".equals(requestLine) ? "{\"id\":123}" : "{}";
        out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.length() + "\r\n\r\n" + body)
                .getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    static String request(InputStream in, OutputStream out) throws IOException {
        out.write("GET /bikes/123 HTTP/1.1\r\nHost: api.example.com\r\nConnection: close\r\n\r\n"
                .getBytes(StandardCharsets.US_ASCII));
        out.flush();
        String response = new String(in.readAllBytes(), StandardCharsets.US_ASCII);
        return response.lines().findFirst().orElse("") + " / " + response.substring(response.indexOf("\r\n\r\n") + 4);
    }

    // ── 아래 계층: 주소의 종류만 달라요 ──
    static void run(String name, ProtocolFamily family, SocketAddress bind) throws Exception {
        ServerSocketChannel opened;
        try {
            opened = ServerSocketChannel.open(family);
            opened.bind(bind);
        } catch (UnsupportedOperationException | IOException e) {
            System.out.printf("%-12s 이 컴퓨터에서는 쓸 수 없어요 (%s)%n", name, e.getMessage());
            return;
        }
        try (var server = opened) {
            Thread.ofVirtual().start(() -> {
                try (var c = server.accept()) {
                    serve(Channels.newInputStream(c), Channels.newOutputStream(c));
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
            try (var client = SocketChannel.open(family)) {
                client.connect(server.getLocalAddress());
                String result = request(Channels.newInputStream(client), Channels.newOutputStream(client));
                System.out.printf("%-12s %-28s %s%n", name, client.getRemoteAddress(), result);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        run("TCP/IPv4", StandardProtocolFamily.INET, new InetSocketAddress("127.0.0.1", 0));
        run("TCP/IPv6", StandardProtocolFamily.INET6, new InetSocketAddress("::1", 0));
        Path sock = Files.createTempDirectory("net").resolve("bike.sock");
        run("Unix 소켓", StandardProtocolFamily.UNIX, UnixDomainSocketAddress.of(sock));
        Files.deleteIfExists(sock);
    }
}
