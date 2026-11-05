import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.*;

/**
 * 아주 작은 HTTP/2 서버 — TLS + ALPN으로 "h2"를 고르고, 프레임을 읽어 기록하고, GET마다 짧은 응답을 줘요.
 * HPACK은 풀지 않아요: 응답 헤더는 정적 표의 8번(:status 200) 한 바이트(0x88)만 보내요. 관찰용이에요.
 */
public class H2Mini implements AutoCloseable {
    static final String[] TYPES = { "DATA", "HEADERS", "PRIORITY", "RST_STREAM", "SETTINGS", "PUSH_PROMISE", "PING", "GOAWAY", "WINDOW_UPDATE", "CONTINUATION" };
    static final Map<Integer, String> SETTING = Map.of(1, "HEADER_TABLE_SIZE", 2, "ENABLE_PUSH", 3, "MAX_CONCURRENT_STREAMS", 4, "INITIAL_WINDOW_SIZE", 5, "MAX_FRAME_SIZE", 6, "MAX_HEADER_LIST_SIZE");

    final SSLServerSocket server;
    final List<String> log = Collections.synchronizedList(new ArrayList<>());
    final AtomicInteger connections = new AtomicInteger();
    final Thread acceptor;

    H2Mini(SSLContext ctx) throws IOException {
        server = (SSLServerSocket) ctx.getServerSocketFactory().createServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        SSLParameters p = server.getSSLParameters();
        p.setApplicationProtocols(new String[] { "h2", "http/1.1" });      // 서버가 고를 수 있는 프로토콜(ALPN)
        server.setSSLParameters(p);
        acceptor = Thread.ofPlatform().daemon().start(() -> {
            try { while (true) { SSLSocket s = (SSLSocket) server.accept(); connections.incrementAndGet(); Thread.ofVirtual().start(() -> handle(s)); } }
            catch (IOException e) { }
        });
    }

    int port() { return server.getLocalPort(); }

    void handle(SSLSocket s) {
        try (s) {
            s.startHandshake();
            log.add("연결 #" + connections.get() + ": TLS " + s.getSession().getProtocol() + ", ALPN 협상 결과 = " + s.getApplicationProtocol());
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            OutputStream out = new BufferedOutputStream(s.getOutputStream());
            byte[] preface = in.readNBytes(24);
            log.add("  ← 연결 서문 " + preface.length + "바이트: \"" + new String(preface, StandardCharsets.US_ASCII).replace("\r\n", "↵") + "\"");
            frame(out, 4, 0, 0, new byte[0]);                                // 서버도 SETTINGS로 시작
            while (true) {
                byte[] h = in.readNBytes(9);
                if (h.length < 9) break;
                int len = ((h[0] & 0xff) << 16) | ((h[1] & 0xff) << 8) | (h[2] & 0xff), type = h[3] & 0xff, flags = h[4] & 0xff;
                int stream = ((h[5] & 0x7f) << 24) | ((h[6] & 0xff) << 16) | ((h[7] & 0xff) << 8) | (h[8] & 0xff);
                byte[] payload = in.readNBytes(len);
                String name = type < TYPES.length ? TYPES[type] : "TYPE" + type;
                String detail = "";
                if (type == 4 && (flags & 1) == 0) {
                    List<String> kv = new ArrayList<>();
                    for (int i = 0; i + 6 <= payload.length; i += 6) kv.add(SETTING.getOrDefault(((payload[i] & 0xff) << 8) | (payload[i + 1] & 0xff), "?") + "=" + (((long) (payload[i + 2] & 0xff) << 24) | ((payload[i + 3] & 0xff) << 16) | ((payload[i + 4] & 0xff) << 8) | (payload[i + 5] & 0xff)));
                    detail = " " + kv;
                    frame(out, 4, 1, 0, new byte[0]);                        // SETTINGS ACK
                } else if (type == 4) detail = " (ACK)";
                else if (type == 8) detail = " +" + (((payload[0] & 0x7f) << 24) | ((payload[1] & 0xff) << 16) | ((payload[2] & 0xff) << 8) | (payload[3] & 0xff));
                else if (type == 1) detail = " 헤더 블록(HPACK) " + len + "바이트" + ((flags & 1) != 0 ? ", END_STREAM" : "");
                log.add("  ← " + name + " 스트림 " + stream + detail);
                if (type == 6 && (flags & 1) == 0) frame(out, 6, 1, 0, payload);
                if (type == 7) break;
                if (type == 1 && (flags & 1) != 0) {                          // 본문 없는 요청(GET)이 끝남 → 응답
                    frame(out, 1, 4, stream, new byte[] { (byte) 0x88 });        // HEADERS: :status 200 (정적 표 8번), END_HEADERS
                    byte[] body = ("stream " + stream + " 응답").getBytes(StandardCharsets.UTF_8);
                    frame(out, 0, 1, stream, body);                          // DATA, END_STREAM
                    log.add("  → HEADERS(:status 200, 1바이트) + DATA " + body.length + "바이트 스트림 " + stream);
                }
                out.flush();
            }
        } catch (IOException e) {
            log.add("  연결 끝: " + e.getClass().getSimpleName());
        }
    }

    static synchronized void frame(OutputStream out, int type, int flags, int stream, byte[] payload) throws IOException {
        out.write(new byte[] { (byte) (payload.length >> 16), (byte) (payload.length >> 8), (byte) payload.length, (byte) type, (byte) flags,
                (byte) (stream >> 24), (byte) (stream >> 16), (byte) (stream >> 8), (byte) stream });
        out.write(payload);
        out.flush();
    }

    public void close() throws IOException { server.close(); }
}
