package ch40;

import static lab.Lab.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** 엘리베이터에서 끊겼다 이어진 화면. 진짜 소켓으로 SSE를 열고 끊고 다시 열어요. */
public class Rejoin {
    record Event(int id, String station, int bikes) {}
    /** 원본. 대여소마다의 지금 수와, 최근 사건 100개만 들고 있어요. */
    static class Live {
        final Map<String, Integer> now = new TreeMap<>(); final Deque<Event> recent = new ArrayDeque<>(); int id = 0; final Random random = new Random(7);
        synchronized void change(int times) { for (int i = 0; i < times; i++) { String s = "S%02d".formatted(random.nextInt(20)); int n = random.nextInt(10); now.put(s, n); recent.add(new Event(++id, s, n)); if (recent.size() > 100) recent.poll(); } notifyAll(); }
        // #region after
        /** last 뒤의 사건들. 너무 오래돼 이어 줄 수 없으면 null */
        synchronized List<Event> after(int last) {
            if (last < id - recent.size()) return null;         // 이미 버린 것이 끼어 있어요
            return recent.stream().filter(e -> e.id > last).toList();
        }
        // #endregion
        synchronized String snapshot() { return id + "|" + now; }
        synchronized void sleepUntilAfter(int last) throws InterruptedException { while (id <= last) wait(); }
    }
    static void serve(Socket k, Live live, long expires) throws Exception {
        var in = new BufferedInputStream(k.getInputStream()); var h = new HashMap<String, String>(); String first = Ways.header(in, h); if (first == null) return; var out = k.getOutputStream();
        if (first.startsWith("GET /now")) { Ways.write(out, "HTTP/1.1 200 OK\r\nConnection: close\r\n\r\n" + live.snapshot()); k.close(); return; }
        Ways.write(out, "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\n\r\n");
        // #region stream
        int last = h.containsKey("last-event-id")
            ? Integer.parseInt(h.get("last-event-id")) : live.id;    // 처음이면 지금부터
        while (System.currentTimeMillis() < expires) {               // 출입증이 끝나면 닫아요
            var missed = live.after(last);
            if (missed == null) {                                    // 처음부터 다시 받으세요
                Ways.write(out, "event: reset\ndata: \n\n"); break;
            }
            for (var e : missed) {
                String body = "id: %d\ndata: %s %d\n\n";
                Ways.write(out, body.formatted(e.id, e.station, e.bikes));
                last = e.id;
            }
            live.sleepUntilAfter(last);
        }
        // #endregion
        k.close();
    }
    /** 화면. 받은 대로 고치고 마지막 id를 기억해요. */
    static class Screen {
        final Map<String, Integer> shown = new TreeMap<>(); int last = 0, got = 0, resets = 0; Socket k; Thread reader; final int port; final boolean remember;
        Screen(int port, boolean remember) { this.port = port; this.remember = remember; }
        void load() throws Exception { try (var s = new Socket("127.0.0.1", port)) { Ways.write(s.getOutputStream(), "GET /now HTTP/1.1\r\nHost: x\r\n\r\n"); String all = new String(s.getInputStream().readAllBytes()); String body = all.substring(all.indexOf("\r\n\r\n") + 4); last = Integer.parseInt(body.substring(0, body.indexOf('|'))); shown.clear(); String m = body.substring(body.indexOf('{') + 1, body.length() - 1); if (!m.isEmpty()) for (var p : m.split(", ")) shown.put(p.split("=")[0], Integer.parseInt(p.split("=")[1])); } }
        void listen() throws Exception {
            k = new Socket("127.0.0.1", port); Ways.write(k.getOutputStream(), "GET /events HTTP/1.1\r\nHost: x\r\n" + (remember ? "Last-Event-ID: " + last + "\r\n" : "") + "\r\n"); var in = new BufferedInputStream(k.getInputStream()); Ways.header(in, new HashMap<>());
            reader = new Thread(() -> { try { for (String l; (l = Ways.line(in)) != null; ) { if (l.equals("event: reset")) { resets++; load(); listen(); return; } if (l.startsWith("id: ")) { last = Integer.parseInt(l.substring(4)); var d = Ways.line(in).substring(6).split(" "); shown.put(d[0], Integer.parseInt(d[1])); got++; } } } catch (Exception e) { /* 끊겼어요 */ } }); reader.setDaemon(true); reader.start(); Thread.sleep(80);
        }
        void cut() throws Exception { k.close(); reader.join(); }
        long wrong(Live live) { return live.now.entrySet().stream().filter(e -> !e.getValue().equals(shown.get(e.getKey()))).count(); }
    }
    static ServerSocket server(Live live, long lifeMs) throws Exception { var s = new ServerSocket(0, 50, InetAddress.getLoopbackAddress()); Thread.ofPlatform().daemon().start(() -> { while (true) try { var k = s.accept(); Thread.ofPlatform().daemon().start(() -> { try { serve(k, live, System.currentTimeMillis() + lifeMs); } catch (Exception e) { /* 단말이 끊었어요 */ } }); } catch (IOException e) { return; } }); return s; }

    static void away(String name, boolean remember, int missed) throws Exception {
        var live = new Live(); live.change(40); var s = server(live, 60_000); var screen = new Screen(s.getLocalPort(), remember); screen.load(); screen.listen(); live.change(5); Thread.sleep(80); screen.cut();
        live.change(missed); Thread.sleep(50); screen.got = 0; screen.listen(); Thread.sleep(150); live.change(3); Thread.sleep(150);
        say("%s놓침 %3d건, 이은 뒤 받음 %2d건, 다시 %d번, 틀림 %d곳", pad(name, 24), missed, screen.got, screen.resets, screen.wrong(live)); s.close();
    }
    static void gap(String name, boolean remember) throws Exception {                   // 전체를 받고 듣기 시작하는 사이에 바뀜
        var live = new Live(); live.change(40); var s = server(live, 60_000); var screen = new Screen(s.getLocalPort(), remember); screen.load(); live.change(6); screen.listen(); Thread.sleep(100);
        say("%s사이에 바뀜 %d건, 틀림 %d곳", pad(name, 24), 6, screen.wrong(live)); s.close();
    }
    public static void main(String[] a) throws Exception {
        say("[끊겼다 이어짐]"); away("그냥 다시 열기", false, 8); away("마지막 번호를 말하기", true, 8); away("번호가 너무 오래됨", true, 150);
        say("[전체를 받고 나서 듣기 시작]"); gap("번호 없이 듣기", false); gap("전체의 번호부터 듣기", true);
        say("[로그아웃한 뒤]"); for (long life : new long[] {60_000, 300}) { var live = new Live(); var s = server(live, life); var screen = new Screen(s.getLocalPort(), true); screen.listen(); Thread.sleep(400); live.change(1); Thread.sleep(50); live.change(20); Thread.sleep(150); say("%s로그아웃 뒤 받은 %d건", pad(life == 300 ? "출입증이 끝나면 닫기" : "열어 둔 채로", 26), screen.got); s.close(); }
        System.exit(0);
    }
}
