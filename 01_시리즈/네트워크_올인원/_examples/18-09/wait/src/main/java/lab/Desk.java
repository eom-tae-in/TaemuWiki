package lab;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 느린 모습이 서로 다른 다섯 서버예요. */
class Desk {
    static final int LATE = 8081, DRIP = 8082, DEAF = 8083, FULL = 8084, PAY = 8085;
    static final ExecutorService staff = Executors.newVirtualThreadPerTaskExecutor();
    static final AtomicInteger paid = new AtomicInteger();
    // 붙잡아 두지 않으면 GC가 소켓을 닫아서 "연결 거부"로 바뀌어요
    static final List<Closeable> keep = new ArrayList<>();
    static int late = 2_000;                                    // LATE가 답하기까지(ms)

    interface Work { void on(InputStream in, OutputStream out) throws Exception; }

    static void open() throws Exception {
        // 늦게 답해요
        door(LATE, (in, out) -> { head(in); Thread.sleep(late); say(out, "ok"); });
        // 답의 머리는 바로, 본문은 0.3초마다 한 글자
        door(DRIP, (in, out) -> {
            head(in);
            out.write("HTTP/1.1 200 OK\r\nContent-Length: 10\r\n\r\n".getBytes());
            for (int i = 0; i < 10; i++) { Thread.sleep(300); out.write('x'); }
        });
        // 연결은 받지만 읽지도 말하지도 않아요
        door(DEAF, (in, out) -> Thread.sleep(60_000));
        // 결제에 1초 걸려요. 손님이 떠나도 끝까지 해요
        door(PAY, (in, out) -> { head(in); Thread.sleep(1_000); paid.incrementAndGet(); say(out, "paid"); });
        // 커널의 줄을 채워서 다음 SYN이 버려지게 해요
        keep.add(new ServerSocket(FULL, 1));
        for (int i = 0; i < 2; i++) keep.add(new Socket("127.0.0.1", FULL));
    }

    static void door(int port, Work work) throws IOException {
        var door = new ServerSocket(port);
        staff.submit((Callable<Void>) () -> {
            while (true) {
                var s = door.accept();
                staff.submit((Callable<Void>) () -> {
                    try (s) { work.on(s.getInputStream(), s.getOutputStream()); }
                    return null;
                });
            }
        });
    }

    static void head(InputStream in) throws IOException {
        var b = new StringBuilder();
        int c;
        while (b.indexOf("\r\n\r\n") < 0 && (c = in.read()) >= 0) b.append((char) c);
    }

    static void say(OutputStream out, String body) throws IOException {
        out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + body.length() + "\r\n\r\n" + body).getBytes());
    }
}
