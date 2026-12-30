import java.net.URI;
import java.net.http.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 쉬지 않고 보내는 서버의 손님들.  java Flow.java stuck 초 | late 초 */
public class Flow {
    static final HttpClient http = HttpClient.newHttpClient();
    static class Guest implements WebSocket.Listener {
        final int each; final boolean reads; final AtomicLong got = new AtomicLong(); volatile long age; final StringBuilder half = new StringBuilder(); WebSocket line;
        /** each: 하나를 처리하는 데 걸리는 밀리초. reads가 거짓이면 붙기만 하고 읽지 않아요 */
        Guest(String name, int each, boolean reads) throws Exception { this.each = each; this.reads = reads; line = http.newWebSocketBuilder().buildAsync(URI.create("ws://localhost:8080/feed?name=" + name), this).get(); }
        @Override public void onOpen(WebSocket ws) { if (reads) ws.request(1); }
        @Override public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            half.append(data);
            if (last) { long made = Long.parseLong(half.substring(0, 40).split(" ")[1]); half.setLength(0); if (each > 0) try { Thread.sleep(each); } catch (InterruptedException e) { }
                age = System.currentTimeMillis() - made; got.incrementAndGet(); ws.sendText("ok", true); }      // 다 처리한 다음에 답해요
            ws.request(1); return null; }
    }
    static String state() throws Exception { return http.send(HttpRequest.newBuilder(URI.create("http://localhost:8080/feed-state")).build(), HttpResponse.BodyHandlers.ofString()).body().strip(); }
    public static void main(String[] a) throws Exception {
        int secs = Integer.parseInt(a[1]);
        if (a[0].equals("stuck")) {                                                     // 빠른 손님과, 읽지 않는 손님
            var fast = new Guest("fast", 0, true); var slow = new Guest("slow", 0, false); long before = 0;
            for (int s = 1; s <= secs; s++) { Thread.sleep(1000); long now = fast.got.get(); String st = state();
                System.out.printf("%2d초: 빠른 손님이 1초에 받은 것 %4d개, 느린 손님 %s%n", s, now - before, st.contains("slow=") ? "줄에 " + st.replaceAll(".*slow=(\\d+).*", "$1") + "개" : "끊김"); before = now; }
        } else {                                                                        // 하나를 처리하는 데 0.1초 걸리는 손님
            var one = new Guest("one", 100, true); Thread.sleep(secs * 1000L);
            System.out.printf("%d초 뒤: 처리한 것 %d개, 방금 처리한 값은 %.1f초 전 것, 서버 %s%n", secs, one.got.get(), one.age / 1e3, state());
        }
        System.exit(0);
    }
}
