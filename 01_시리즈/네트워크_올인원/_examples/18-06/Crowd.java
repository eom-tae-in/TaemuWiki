import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** 손님이 50ms마다 한 명씩 와서 부탁해요.  Crowd.java 경로 손님수 참는시간(ms) */
class Crowd {
    public static void main(String[] args) throws Exception {
        String path = args[0]; int n = Integer.parseInt(args[1]), patience = Integer.parseInt(args[2]); var out = new ConcurrentSkipListMap<Integer, String>();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 1; i <= n; i++) { int me = i; ex.submit(() -> out.put(me, visit(path, patience))); Thread.sleep(50); }
        }
        out.forEach((i, s) -> System.out.printf("손님 %2d  %s%n", i, s));
    }
    static String visit(String path, int patience) {
        long t = System.nanoTime(); String at = "연결을 못 함  ";
        try (var s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", 8080), patience); at = "연결 %,5dms".formatted(ms(t));
            s.setSoTimeout(Math.max(1, patience - (int) ms(t))); s.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: a\r\nConnection: close\r\n\r\n").getBytes());
            String r = new String(s.getInputStream().readAllBytes()); return at + "  답 %,6dms  %s".formatted(ms(t), r.isEmpty() ? "답 없이 끊김" : r.substring(9, 12));
        } catch (Exception e) { return at + "  포기 %,5dms  %s".formatted(ms(t), e.getMessage()); }
    }
    static long ms(long t) { return (System.nanoTime() - t) / 1_000_000; }
}
