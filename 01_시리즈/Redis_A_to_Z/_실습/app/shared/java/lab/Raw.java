package lab;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** 라이브러리 없이 소켓에 직접 쓰는 가장 작은 Redis 클라이언트. 무엇이 언제 나가는지 보려고 써요. */
public final class Raw implements AutoCloseable {
    private final Socket socket;
    private final OutputStream out;
    private final DataInputStream in;

    public Raw(int port) {
        try {
            socket = new Socket("127.0.0.1", port); socket.setTcpNoDelay(true); socket.setSoTimeout(20_000);
            out = new BufferedOutputStream(socket.getOutputStream(), 1 << 16);
            in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 1 << 16));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    /** 쓰기 버퍼에만 담아요. flush를 불러야 나가요. */
    public Raw put(String... words) throws IOException {
        var b = new StringBuilder("*" + words.length + "\r\n");
        for (String w : words) b.append('$').append(w.getBytes(StandardCharsets.UTF_8).length).append("\r\n").append(w).append("\r\n");
        out.write(b.toString().getBytes(StandardCharsets.UTF_8));
        return this;
    }
    public void flush() throws IOException { out.flush(); }
    /** 답 하나를 읽어요. 오류는 -로 시작하는 글자로 돌려줘요. */
    public String take() throws IOException {
        String head = line();
        switch (head.charAt(0)) {
            case '$' -> {
                int n = Integer.parseInt(head.substring(1));
                if (n < 0) return null;
                byte[] body = new byte[n]; in.readFully(body); in.skipNBytes(2);
                return new String(body, StandardCharsets.UTF_8);
            }
            case '*' -> {
                int n = Integer.parseInt(head.substring(1));
                if (n < 0) return null;
                var all = new java.util.ArrayList<String>();
                for (int i = 0; i < n; i++) all.add(take());
                return all.toString();
            }
            case '-' -> { return head; }
            default -> { return head.substring(1); }
        }
    }
    public String ask(String... words) throws IOException { put(words).flush(); return take(); }
    private String line() throws IOException {
        var b = new ByteArrayOutputStream();
        for (int c; (c = in.read()) != '\r'; b.write(c)) if (c < 0) throw new EOFException("연결이 끊겼어요");
        in.read();
        return b.toString(StandardCharsets.UTF_8);
    }
    @Override public void close() { try { socket.close(); } catch (IOException ignored) { } }
}
