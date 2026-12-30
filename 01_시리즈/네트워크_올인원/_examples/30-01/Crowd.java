import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 손님들. 답과 상관없이 정한 빠르기로 와요.  java Crowd http://10.0.10.87:8080/ rate=100 sec=20 [patience=5000] [burst=8:600](8초부터 600) */
class Crowd {
    public static void main(String[] a) throws Exception {
        var u = URI.create(a[0]); Map<String, String> o = new HashMap<>(Map.of("rate", "100", "sec", "20", "patience", "5000", "burst", "9999:0"));
        for (int i = 1; i < a.length; i++) { var kv = a[i].split("=", 2); o.put(kv[0], kv[1]); }
        int sec = Integer.parseInt(o.get("sec")), from = Integer.parseInt(o.get("burst").split(":")[0]), many = Integer.parseInt(o.get("burst").split(":")[1]), wait = Integer.parseInt(o.get("patience"));
        var ok = new AtomicIntegerArray(sec); var bad = new AtomicIntegerArray(sec); var took = new AtomicLongArray(sec); var why = new ConcurrentHashMap<String, Integer>();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.nanoTime(); double next = 0;
            while (next < sec) {
                while ((System.nanoTime() - start) / 1e9 < next) Thread.sleep(1);
                int s = (int) next; ex.submit(() -> {
                    long t = System.nanoTime(); String r;
                    try (var k = new Socket()) {
                        k.connect(new InetSocketAddress(u.getHost(), u.getPort()), wait); k.setSoTimeout(wait);
                        k.getOutputStream().write(("GET / HTTP/1.1\r\nHost: api\r\nConnection: close\r\n\r\n").getBytes());
                        String line = new BufferedReader(new InputStreamReader(k.getInputStream())).readLine(); r = line == null ? "끊김" : line.split(" ")[1];
                    } catch (IOException e) { r = e.getMessage(); }
                    took.addAndGet(s, (System.nanoTime() - t) / 1000);
                    if (r.equals("200")) ok.incrementAndGet(s); else { bad.incrementAndGet(s); why.merge(r, 1, Integer::sum); }
                });
                next += 1.0 / (next >= from ? many : Integer.parseInt(o.get("rate")));
            }
        }
        System.out.println("손님이 본 것   초: 성공/실패 평균ms"); var b = new StringBuilder();
        for (int i = 0; i < sec; i++) b.append(i).append(": ").append(ok.get(i)).append('/').append(bad.get(i)).append(' ').append(took.get(i) / 1000 / Math.max(1, ok.get(i) + bad.get(i))).append(i % 5 == 4 ? "\n" : "   ");
        System.out.print(b.append(b.charAt(b.length() - 1) == '\n' ? "" : "\n")); if (!why.isEmpty()) System.out.println("실패의 까닭 " + why);
    }
}
