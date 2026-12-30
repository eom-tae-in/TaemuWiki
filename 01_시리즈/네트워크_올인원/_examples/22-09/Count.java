import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 서버 세 대가 한 손님의 요청 300개를 나눠 받아요. 한도는 100이에요.  java Count.java redis주소 따로|읽고쓰기|한번에 */
class Count {
    static class Redis implements AutoCloseable {             // Redis의 약속(RESP)을 직접 써요. 실제로는 Lettuce를 써요
        final Socket s; final InputStream in; Redis(String h) throws IOException { s = new Socket(h, 6379); s.setTcpNoDelay(true); in = new BufferedInputStream(s.getInputStream()); }
        String line() throws IOException { var b = new StringBuilder(); int c; while ((c = in.read()) != '\r') b.append((char) c); in.read(); return b.toString(); }
        String call(String... a) throws IOException {
            var b = new StringBuilder("*" + a.length + "\r\n"); for (var x : a) b.append("$" + x.getBytes(StandardCharsets.UTF_8).length + "\r\n" + x + "\r\n");
            s.getOutputStream().write(b.toString().getBytes(StandardCharsets.UTF_8)); String r = line();
            if (r.charAt(0) == '-') throw new IOException(r);
            if (r.charAt(0) != '$') return r.substring(1); return r.equals("$-1") ? null : line(); }
        public void close() throws IOException { s.close(); } }

    static final String LUA = """
        local n = redis.call('INCR', KEYS[1])
        if n == 1 then redis.call('EXPIRE', KEYS[1], ARGV[2]) end
        return n <= tonumber(ARGV[1]) and 1 or 0""";

    public static void main(String[] a) throws Exception {
        try (var r = new Redis(a[0])) { r.call("DEL", "mina"); }
        var local = new AtomicInteger[] { new AtomicInteger(), new AtomicInteger(), new AtomicInteger() };
        var ok = new AtomicInteger(); var go = new CountDownLatch(1);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 300; i++) { int server = i % 3;
                pool.submit(() -> { try (var r = new Redis(a[0])) { go.await();
                    boolean pass = switch (a[1]) {
                        case "따로" -> local[server].incrementAndGet() <= 100;              // 서버마다 제 메모리에
                        case "읽고쓰기" -> { String n = r.call("GET", "mina");               // 읽고, 견주고, 쓰기
                            boolean p = n == null || Integer.parseInt(n) < 100; if (p) r.call("INCR", "mina"); yield p; }
                        default -> r.call("EVAL", LUA, "1", "mina", "100", "10").equals("1"); };   // 한 번에
                    if (pass) ok.incrementAndGet(); return null; } }); }
            Thread.sleep(1000); go.countDown();
        }
        System.out.println(a[1] + ": 300개 중 통과 " + ok);
    }
}
