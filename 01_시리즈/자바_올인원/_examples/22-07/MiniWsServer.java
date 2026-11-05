import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** 아주 작은 WebSocket 서버(RFC 6455) — 핸드셰이크, 프레임 읽기(마스크 풀기), 텍스트 에코, ping→pong, close 응답. 관찰용이에요. */
public class MiniWsServer implements AutoCloseable {
    static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    static final Map<Integer, String> OPS = Map.of(0, "이어짐", 1, "텍스트", 2, "이진", 8, "close", 9, "ping", 10, "pong");
    final ServerSocket server;
    final List<String> log = Collections.synchronizedList(new ArrayList<>());

    MiniWsServer() throws IOException {
        server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        Thread.ofPlatform().daemon().start(() -> {
            try { while (true) { Socket s = server.accept(); Thread.ofVirtual().start(() -> handle(s)); } } catch (IOException e) { }
        });
    }

    int port() { return server.getLocalPort(); }

    static String accept(String key) throws Exception {
        byte[] sha1 = MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(StandardCharsets.US_ASCII));
        return Base64.getEncoder().encodeToString(sha1);
    }

    void handle(Socket s) {
        try (s) {
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            OutputStream out = s.getOutputStream();
            Map<String, String> headers = new LinkedHashMap<>();
            String request = readLine(in), line;
            while (!(line = readLine(in)).isEmpty()) { int c = line.indexOf(':'); headers.put(line.substring(0, c).trim().toLowerCase(), line.substring(c + 1).trim()); }
            log.add("  ← " + request);
            for (String h : List.of("upgrade", "connection", "sec-websocket-version", "sec-websocket-key"))
                log.add("     " + h + ": " + (h.equals("sec-websocket-key") ? "(무작위 16바이트를 base64로)" : headers.get(h)));
            String resp = "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept(headers.get("sec-websocket-key")) + "\r\n\r\n";
            out.write(resp.getBytes(StandardCharsets.US_ASCII));
            log.add("  → HTTP/1.1 101 Switching Protocols (Sec-WebSocket-Accept = SHA-1(키 + 고정 GUID)의 base64)");
            send(out, 1, "서버가 먼저: 공지 1".getBytes(StandardCharsets.UTF_8));
            log.add("  → [텍스트] \"서버가 먼저: 공지 1\" (요청 없이 서버가 보냄, 마스크 없음)");
            StringBuilder frag = new StringBuilder();
            while (true) {
                int b0 = in.read(), b1 = in.read();
                if (b0 < 0 || b1 < 0) break;
                boolean fin = (b0 & 0x80) != 0, masked = (b1 & 0x80) != 0;
                int op = b0 & 0x0f;
                long len = b1 & 0x7f;
                if (len == 126) len = in.readUnsignedShort(); else if (len == 127) len = in.readLong();
                byte[] mask = masked ? in.readNBytes(4) : null;
                byte[] p = in.readNBytes((int) len);
                if (masked) for (int i = 0; i < p.length; i++) p[i] ^= mask[i % 4];
                String text = (op == 1 || op == 0) ? new String(p, StandardCharsets.UTF_8) : op == 8 && p.length >= 2 ? "코드 " + (((p[0] & 0xff) << 8) | (p[1] & 0xff)) + " \"" + new String(p, 2, p.length - 2, StandardCharsets.UTF_8) + "\"" : new String(p, StandardCharsets.UTF_8);
                log.add(String.format("  ← [%s] FIN=%d MASK=%d 길이=%d \"%s\"", OPS.getOrDefault(op, "?" + op), fin ? 1 : 0, masked ? 1 : 0, len, text));
                if (op == 9) { send(out, 10, p); log.add("  → [pong] 같은 내용으로"); }
                else if (op == 8) { send(out, 8, p); log.add("  → [close] 같은 코드로 답하고 TCP 종료"); break; }
                else if (op == 1 || op == 0) {
                    frag.append(text);
                    if (fin) { String msg = frag.toString(); frag.setLength(0); send(out, 1, ("에코: " + msg.toUpperCase()).getBytes(StandardCharsets.UTF_8)); log.add("  → [텍스트] \"에코: " + msg.toUpperCase() + "\""); }
                }
            }
        } catch (Exception e) {
            log.add("  연결 오류: " + e);
        }
    }

    static synchronized void send(OutputStream out, int op, byte[] p) throws IOException {
        ByteArrayOutputStream f = new ByteArrayOutputStream();
        f.write(0x80 | op);                                      // FIN=1
        if (p.length < 126) f.write(p.length);                   // 서버→클라 프레임은 마스크 안 함
        else { f.write(126); f.write(p.length >> 8); f.write(p.length); }
        f.write(p);
        out.write(f.toByteArray());
        out.flush();
    }

    static String readLine(DataInputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1 && c != '\n') if (c != '\r') sb.append((char) c);
        return sb.toString();
    }

    public void close() throws IOException { server.close(); }
}
