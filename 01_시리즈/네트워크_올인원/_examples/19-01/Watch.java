import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** 60초 동안 주문의 소식 셋을 기다리는 손님들. java Watch.java  (요청 수, 오간 바이트, 늦게 안 시간을 세요) */
class Watch {
    static final long END = System.currentTimeMillis() + 60_000;

    static String watch(String name, String path, long every) throws Exception {
        int asked = 0, empty = 0, seen = 0; long out = 0, in = 0; var late = new ArrayList<Long>();
        try (var s = new Socket("localhost", 8080)) {
            s.setSoTimeout(30_000);
            var r = new BufferedInputStream(s.getInputStream());
            while (System.currentTimeMillis() < END) {
                byte[] ask = ("GET " + path + "?after=" + seen + " HTTP/1.1\r\nHost: api.example.com\r\n"
                    + "User-Agent: Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36\r\n"
                    + "Accept: application/json\r\nCookie: SESSION=9f2c1b7e4a6d4c0f8e3b5a7d9c1f2e4b\r\n\r\n").getBytes(StandardCharsets.UTF_8);
                try {
                    s.getOutputStream().write(ask); asked++; out += ask.length;
                    s.setSoTimeout((int) Math.max(1, END - System.currentTimeMillis()));
                    String head = "", line; int len = 0;
                    while (!(line = line(r)).isEmpty()) {
                        in += line.length() + 2; head += line + "\n";
                        if (line.toLowerCase().startsWith("content-length:")) len = Integer.parseInt(line.substring(15).trim());
                        if (line.equalsIgnoreCase("Transfer-Encoding: chunked")) len = -1;
                    }
                    in += 2;
                    String body = "";
                    if (len == -1) for (int n; ; ) { String h = line(r); n = Integer.parseInt(h, 16); in += h.length() + 4 + n; body += new String(r.readNBytes(n), StandardCharsets.UTF_8); line(r); if (n == 0) break; }
                    else { body = new String(r.readNBytes(len), StandardCharsets.UTF_8); in += len; }
                    if (head.contains(" 200")) { seen++; late.add(System.currentTimeMillis() - Long.parseLong(body.replaceAll(".*\"at\":(\\d+).*", "$1"))); }
                    else empty++;
                } catch (SocketTimeoutException e) { break; }
                if (every > 0) Thread.sleep(every);
            }
        }
        return "%-12s 요청 %2d번(빈 답 %2d) 바이트 %,6d 늦게 안 시간 %s ms".formatted(name, asked, empty, out + in, late);
    }

    static String line(InputStream in) throws IOException {
        var b = new ByteArrayOutputStream(); for (int c; (c = in.read()) != '\n' && c >= 0; ) if (c != '\r') b.write(c);
        return b.toString(StandardCharsets.UTF_8);
    }

    public static void main(String[] a) throws Exception {
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var jobs = List.of(pool.submit(() -> watch("1초마다", "/news", 1000)), pool.submit(() -> watch("5초마다", "/news", 5000)),
                               pool.submit(() -> watch("Long Polling", "/news/wait", 0)));
            pool.submit(() -> {
                var http = java.net.http.HttpClient.newHttpClient(); long start = System.currentTimeMillis();
                for (var e : List.of(Map.entry(7_300, "accepted"), Map.entry(19_800, "picked"), Map.entry(41_200, "delivered"))) {
                    Thread.sleep(start + e.getKey() - System.currentTimeMillis());
                    http.send(java.net.http.HttpRequest.newBuilder(URI.create("http://localhost:8080/news?text=" + e.getValue()))
                        .POST(java.net.http.HttpRequest.BodyPublishers.noBody()).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
                }
                return null;
            });
            for (var j : jobs) System.out.println(j.get());
        }
    }
}
