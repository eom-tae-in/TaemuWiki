import java.net.*;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.util.*;

/** 스레드 하나로 손님 수만 명이 되어 붙어 있어요.  java Many.java 서버주소 2000 5000 10000 */
public class Many {
    static final HttpClient http = HttpClient.newHttpClient();
    static String get(String host, String path) throws Exception { return http.send(HttpRequest.newBuilder(URI.create("http://" + host + ":8080" + path)).build(), HttpResponse.BodyHandlers.ofString()).body().strip(); }
    public static void main(String[] a) throws Exception {
        String host = a[0]; byte[] hi = ("GET /live HTTP/1.1\r\nHost: " + host + "\r\nConnection: Upgrade\r\nUpgrade: websocket\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n\r\n").getBytes();
        var sel = Selector.open(); var in = ByteBuffer.allocateDirect(4096); int open = 0; long base = Long.parseLong(get(host, "/heap").split(" ")[1]);
        for (int i = 1; i < a.length; i++) {
            int goal = Integer.parseInt(a[i]), asked = open;
            while (open < goal) {
                while (asked < goal && asked - open < 200) { var c = SocketChannel.open(new InetSocketAddress(host, 8080)); c.write(ByteBuffer.wrap(hi)); c.configureBlocking(false); c.register(sel, SelectionKey.OP_READ); asked++; }
                sel.select(); for (var it = sel.selectedKeys().iterator(); it.hasNext(); it.remove()) { var c = (SocketChannel) it.next().channel(); in.clear(); if (c.read(in) < 0) throw new IllegalStateException("끊김"); open++; }
            }
            Thread.sleep(1500); String[] h = get(host, "/heap").split(" "); long more = Long.parseLong(h[1]) - base;
            System.out.printf("%,6d명: 늘어난 힙 %,.0fMB, 한 명에 %.1fKB%n", open, more / 1e6, more / 1e3 / open);
        }
        for (int k = 0; k < 3; k++) {                                       // 모두에게 한 마디. 첫 손님이 받은 때부터 마지막 손님이 받은 때까지
            var ask = http.sendAsync(HttpRequest.newBuilder(URI.create("http://" + host + ":8080/shout")).build(), HttpResponse.BodyHandlers.ofString());
            int got = 0; long first = 0, last = 0;
            while (got < open) { sel.select(); for (var it = sel.selectedKeys().iterator(); it.hasNext(); it.remove()) { var c = (SocketChannel) it.next().channel(); in.clear(); c.read(in); last = System.nanoTime(); if (got++ == 0) first = last; } }
            System.out.printf("모두에게 한 마디: 첫 손님에서 마지막 손님까지 %dms%n", (last - first) / 1_000_000); ask.join(); Thread.sleep(300);
        }
        if (System.getenv("HOLD") != null) Thread.sleep(1000L * Integer.parseInt(System.getenv("HOLD")));     // 그대로 붙어 있기
        System.exit(0);
    }
}
