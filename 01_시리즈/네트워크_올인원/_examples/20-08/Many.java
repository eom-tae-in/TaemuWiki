import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 손님 여럿이 연결을 열어 두고, 저마다 1초에 한 번쯤 요청해요.  java Many.java 손님 수 초 주소 경로 */
class Many {
    static String line(InputStream in) throws IOException {
        var out = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) { if (c < 0) throw new EOFException(); if (c != '\r') out.append((char) c); }
        return out.toString();
    }

    void main(String[] a) throws Exception {
        int guests = Integer.parseInt(a[0]), seconds = Integer.parseInt(a[1]);
        long end = System.nanoTime() + seconds * 1_000_000_000L;
        var done = new AtomicInteger();
        try (var all = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < guests; i++) all.submit(() -> {
                try (var s = new Socket(a[2], 80)) {
                    var in = new BufferedInputStream(s.getInputStream());
                    while (System.nanoTime() < end) {
                        Thread.sleep(ThreadLocalRandom.current().nextInt(500, 1500));
                        s.getOutputStream().write(("GET " + a[3] + " HTTP/1.1\r\nHost: " + a[2] + "\r\n\r\n").getBytes());
                        int size = 0;
                        for (String l; !(l = line(in)).isEmpty(); ) if (l.startsWith("Content-Length")) size = Integer.parseInt(l.split(": ")[1]);
                        in.readNBytes(size);
                        done.incrementAndGet();
                    }
                }
                return null;
            });
        }
        System.out.println("손님 " + guests + "명, 요청 " + done + "번");
    }
}
