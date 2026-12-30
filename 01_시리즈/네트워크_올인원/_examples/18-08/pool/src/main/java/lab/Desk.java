package lab;

import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 접수대. /slow는 1초 뒤에, 그 밖은 바로 답해요. rude면 연결마다 둘째 요청을 받고 답 없이 끊어요 */
class Desk {
    static final AtomicInteger now = new AtomicInteger(), most = new AtomicInteger(), opened = new AtomicInteger(), got = new AtomicInteger(); static volatile boolean rude;

    static void open() throws IOException {
        var door = new ServerSocket(8081, 1000); var staff = Executors.newVirtualThreadPerTaskExecutor();
        staff.submit((Callable<Void>) () -> { while (true) { var s = door.accept(); opened.incrementAndGet(); most.accumulateAndGet(now.incrementAndGet(), Math::max);
            staff.submit(() -> { try (s) { serve(s); } finally { now.decrementAndGet(); } return null; }); } });
    }
    static void reset() { now.set(0); most.set(0); opened.set(0); got.set(0); }
    static void serve(Socket s) throws Exception {
        var in = new BufferedInputStream(s.getInputStream()); var out = s.getOutputStream();
        for (int n = 1; ; n++) {
            var b = new StringBuilder(); int c; while ((c = in.read()) >= 0) { b.append((char) c); if (b.toString().endsWith("\r\n\r\n")) break; }
            if (c < 0) return; got.incrementAndGet();
            for (String l : b.toString().split("\r\n")) if (l.toLowerCase().startsWith("content-length:")) in.readNBytes(Integer.parseInt(l.substring(15).strip()));
            if (rude && n == 2) return;                                                             // 받았지만 답 없이 끊어요
            if (b.indexOf("/slow") > 0) Thread.sleep(1000);
            out.write("HTTP/1.1 200 OK\r\nContent-Length: 3\r\n\r\nok\n".getBytes()); out.flush();
        }
    }
}
