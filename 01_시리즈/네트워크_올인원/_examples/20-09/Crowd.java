import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** 손님 여럿이 0.5초 사이에 몰려와 하나씩 물어요.  java Crowd.java 손님 수 주소 */
class Crowd {
    static String line(InputStream in) throws IOException {
        var out = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) { if (c < 0) throw new EOFException(); if (c != '\r') out.append((char) c); }
        return out.toString();
    }

    static String ask(Socket s, URI url) throws IOException {
        s.getOutputStream().write("GET %s HTTP/1.1\r\nHost: %s\r\n\r\n".formatted(url.getPath(), url.getHost()).getBytes());
        var in = new BufferedInputStream(s.getInputStream());
        String code = line(in).split(" ")[1]; int size = 0;
        for (String l; !(l = line(in)).isEmpty(); ) if (l.toLowerCase().startsWith("content-length")) size = Integer.parseInt(l.split(": ")[1]);
        in.readNBytes(size);
        return code;
    }

    void main(String[] a) throws Exception {
        int guests = Integer.parseInt(a[0]); var url = URI.create(a[1]);
        var seen = new ConcurrentHashMap<String, Integer>();
        long t = System.nanoTime();
        var all = Executors.newVirtualThreadPerTaskExecutor();
        for (int i = 0; i < guests; i++) all.submit(() -> {
            String got;
            try (var s = new Socket()) {
                Thread.sleep(ThreadLocalRandom.current().nextInt(500));
                s.connect(new InetSocketAddress(url.getHost(), 80), 10_000);
                s.setSoTimeout(30_000); got = ask(s, url);
                s.setSoLinger(true, 0);                    // 여러 번 재도 포트가 모자라지 않게 자리를 바로 비워요
            } catch (IOException e) { got = "실패"; }
            return seen.merge(got, 1, Integer::sum);
        });
        all.close();
        System.out.printf("%d명이 모두 답을 받기까지 %.1f초  %s%n", guests, (System.nanoTime() - t) / 1e9, new TreeMap<>(seen));
    }
}
