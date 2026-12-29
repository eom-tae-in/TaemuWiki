package ch40;

import static lab.Lab.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 단말 100대가 같은 대여소들을 10초 동안 지켜봐요. 그 사이 다섯 번 바뀌어요. 오간 요청과 글자 수, 보이기까지의 시간을 재요. */
public class Ways {
    static final int PHONES = 100; static final double SECONDS = 10; static final double[] CHANGES = {1.3, 2.9, 5.2, 6.1, 8.4};
    static final String HEAD = "Host: api.example.com\r\nUser-Agent: modutta/1.0 (Android 16)\r\nAccept-Language: ko-KR\r\nAuthorization: Bearer " + "x".repeat(200) + "\r\n";

    /** 서버 하나. 바뀔 때마다 version이 하나 늘고, 기다리던 사람을 깨워요. */
    static class Station {
        volatile int version = 0; final long[] at = new long[CHANGES.length + 1];
        synchronized void change() { at[version + 1] = System.nanoTime(); version++; notifyAll(); }
        synchronized int waitAfter(int seen, long ms) throws InterruptedException { long end = System.currentTimeMillis() + ms; while (version <= seen) { long left = end - System.currentTimeMillis(); if (left <= 0) break; wait(left); } return version; }
        String list() { var s = new StringBuilder("{\"version\":" + version + ",\"stations\":["); for (int i = 0; i < 20; i++) s.append(i == 0 ? "" : ",").append("{\"id\":\"S%03d\",\"name\":\"가상 대여소 %d\",\"bikes\":%d}".formatted(i, i, i == 7 ? version : 3)); return s.append("]}").toString(); }
        String one() { return "{\"id\":\"S007\",\"bikes\":" + version + "}"; }
    }
    static String header(BufferedInputStream in, Map<String, String> h) throws IOException {        // 첫 줄을 돌려주고 나머지는 h에
        String first = line(in); if (first == null) return null; for (String l; !(l = line(in)).isEmpty(); ) { int c = l.indexOf(':'); h.put(l.substring(0, c).toLowerCase(), l.substring(c + 1).trim()); } return first;
    }
    static String line(InputStream in) throws IOException { var b = new ByteArrayOutputStream(); int c; while ((c = in.read()) != '\n') { if (c < 0) return null; if (c != '\r') b.write(c); } return b.toString(StandardCharsets.UTF_8); }
    static void write(OutputStream o, String s) throws IOException { o.write(s.getBytes(StandardCharsets.UTF_8)); o.flush(); }

    static void serve(Socket k, Station s) throws Exception {
        var in = new BufferedInputStream(k.getInputStream()); var out = k.getOutputStream();
        while (true) {
            var h = new HashMap<String, String>(); String first = header(in, h); if (first == null) return; String path = first.split(" ")[1]; int seen = Integer.parseInt(h.getOrDefault("if-none-match", "-1"));
            if (path.equals("/events")) {
                // #region sse
                write(out, "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\n\r\n");
                for (int v = seen; ; ) {
                    int now = s.waitAfter(v, 15_000);
                    write(out, now == v ? ":\n\n"                   // 살아 있다는 빈 줄
                        : "id: " + now + "\ndata: " + s.one() + "\n\n");
                    v = now;
                }
                // #endregion
            }
            if (path.equals("/socket")) {
                String accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((h.get("sec-websocket-key") + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes()));
                write(out, "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept + "\r\n\r\n");
                for (int v = seen; ; ) { int now = s.waitAfter(v, 15_000); byte[] b = s.one().getBytes(); out.write(0x81); out.write(b.length); out.write(b); out.flush(); v = now; }
            }
            int now = path.equals("/wait") ? s.waitAfter(seen, 5_000) : s.version;
            if (seen == now) write(out, "HTTP/1.1 304 Not Modified\r\nETag: " + now + "\r\n\r\n");
            else { String body = s.list(); write(out, "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nETag: " + now + "\r\nContent-Length: " + body.getBytes(StandardCharsets.UTF_8).length + "\r\n\r\n" + body); }
        }
    }
    static class Count extends FilterInputStream { final LongAdder n; Count(InputStream in, LongAdder n) { super(in); this.n = n; } @Override public int read() throws IOException { int c = super.read(); if (c >= 0) n.increment(); return c; } @Override public int read(byte[] b, int o, int l) throws IOException { int c = super.read(b, o, l); if (c > 0) n.add(c); return c; } }

    static String run(String name, String path, boolean remember, double every) throws Exception {
        var station = new Station(); var asks = new LongAdder(); var up = new LongAdder(); var down = new LongAdder(); var delay = Collections.synchronizedList(new ArrayList<Double>()); var random = new Random(40);
        var server = new ServerSocket(0, 200, InetAddress.getLoopbackAddress()); var open = Collections.synchronizedList(new ArrayList<Socket>()); var pool = Executors.newCachedThreadPool(r -> { var t = new Thread(r); t.setDaemon(true); return t; });
        pool.submit(() -> { while (true) { var k = server.accept(); open.add(k); pool.submit(() -> { serve(k, station); return null; }); } });
        long t0 = System.nanoTime() + 500_000_000L, end = t0 + (long) (SECONDS * 1e9);
        for (int i = 0; i < PHONES; i++) { double first = random.nextDouble() * every; pool.submit(() -> {
            var k = new Socket(server.getInetAddress(), server.getLocalPort()); open.add(k); var in = new BufferedInputStream(new Count(k.getInputStream(), down)); var out = k.getOutputStream(); int seen = 0;
            if (path.equals("/events") || path.equals("/socket")) {
                String ask = "GET " + path + " HTTP/1.1\r\n" + HEAD + "If-None-Match: 0\r\n" + (path.equals("/socket") ? "Upgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n" : "Accept: text/event-stream\r\n") + "\r\n";
                asks.increment(); up.add(ask.length()); write(out, ask); header(in, new HashMap<>());
                while (true) { int v; if (path.equals("/events")) { String l = line(in); if (l == null) return null; if (!l.startsWith("id: ")) continue; v = Integer.parseInt(l.substring(4)); line(in); } else { if (in.read() < 0) return null; in.readNBytes(in.read()); v = ++seen; } delay.add((System.nanoTime() - station.at[v]) / 1e6); }
            }
            for (long due = t0 + (long) (first * 1e9); due < end; due += (long) (every * 1e9)) {
                long ms = (due - System.nanoTime()) / 1_000_000; if (ms > 0) Thread.sleep(ms);
                String ask = "GET " + path + " HTTP/1.1\r\n" + HEAD + (remember ? "If-None-Match: " + seen + "\r\n" : "") + "\r\n"; asks.increment(); up.add(ask.length()); write(out, ask);
                var h = new HashMap<String, String>(); if (header(in, h) == null) return null; in.readNBytes(Integer.parseInt(h.getOrDefault("content-length", "0"))); int v = Integer.parseInt(h.get("etag")); long now = System.nanoTime();
                for (int j = seen + 1; j <= v; j++) delay.add((now - station.at[j]) / 1e6); seen = v; if (every == 0) due = System.nanoTime();
            } return null; }); }
        for (double at : CHANGES) { Thread.sleep(Math.max(0, (t0 + (long) (at * 1e9) - System.nanoTime()) / 1_000_000)); station.change(); }
        Thread.sleep(Math.max(0, (end - System.nanoTime()) / 1_000_000)); long a = asks.sum(), u = up.sum(), d = down.sum(); for (var k : List.copyOf(open)) k.close(); server.close(); pool.shutdownNow();
        return "%s%,6d번 %,6dKB %,6dKB %,8.0fms %,8.0fms".formatted(pad(name, 26), a, u / 1000, d / 1000, mean(delay), percentile(delay, 100));
    }
    public static void main(String[] a) throws Exception {
        say("단말 100대, 10초, 바뀜 5번     요청   올라감   내려옴   평균 늦음  가장 늦음");
        var jobs = List.<Callable<String>>of(() -> run("2초마다 묻기", "/state", false, 2), () -> run("2초마다, 안 바뀌면 304", "/state", true, 2), () -> run("롱폴링, 5초까지", "/wait", true, 0), () -> run("SSE", "/events", true, 0), () -> run("WebSocket", "/socket", true, 0));
        try (var five = Executors.newFixedThreadPool(5)) { for (var f : five.invokeAll(jobs)) say("%s", f.get()); } System.exit(0);
    }
}
