import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 길이를 앞에 붙여 메시지의 경계를 만들어요. 일부러 바이트를 쪼개고 붙여서 보내도 메시지가 그대로 나오는지 봐요. */
public class Framing {
    static final int MAX = 1 << 20;                                       // 메시지 하나의 상한. 없으면 메모리를 다 쓸 수 있어요

    static byte[] frame(String text) {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(4 + body.length).putInt(body.length).put(body).array();
    }

    static String read(DataInputStream in) throws IOException {
        int length;
        try { length = in.readInt(); } catch (EOFException e) { return null; }   // 메시지 사이에서 끝나면 정상 종료
        if (length < 0 || length > MAX) throw new IOException("길이가 이상해요: " + length);
        byte[] body = in.readNBytes(length);
        if (body.length < length) throw new EOFException("메시지 도중에 연결이 끝났어요: " + body.length + "/" + length);
        return new String(body, StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        var all = new ByteArrayOutputStream();
        for (var m : List.of("주문 1", "주문 2: 자전거 세 대", "", "끝")) all.write(frame(m));
        byte[] bytes = all.toByteArray();
        for (int chunk : new int[] {1, 7, bytes.length}) {
            try (var listen = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
                Thread.ofVirtual().start(() -> {
                    try (var s = new Socket(listen.getInetAddress(), listen.getLocalPort())) {
                        s.setTcpNoDelay(true);
                        for (int i = 0; i < bytes.length; i += chunk) { s.getOutputStream().write(bytes, i, Math.min(chunk, bytes.length - i)); Thread.sleep(2); }
                    } catch (Exception e) { e.printStackTrace(); }
                });
                try (var s = listen.accept(); var in = new DataInputStream(new BufferedInputStream(s.getInputStream()))) {
                    var got = new ArrayList<String>();
                    for (String m; (m = read(in)) != null; ) got.add("[" + m + "]");
                    System.out.printf("%d바이트씩 보냄: 메시지 %d개 %s%n", chunk, got.size(), String.join(" ", got));
                }
            }
        }
        var bad = new DataInputStream(new ByteArrayInputStream("GET / HTTP/1.1\r\n".getBytes()));
        try { read(bad); } catch (IOException e) { System.out.println("다른 프로토콜이 오면: " + e.getMessage()); }
    }
}
