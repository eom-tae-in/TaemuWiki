import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 주문 서비스. 요청마다 결제사를 한 번 불러요. 1초마다 네 가지 숫자를 적어요.
    java Order [threads=20 connect=1000 read=2000 retry=0 pay=pay.example.com:8080] */
class Order {
    static final Map<String, String> O = new HashMap<>(Map.of("threads", "20", "connect", "1000", "read", "2000", "retry", "0", "pay", "pay.example.com:8080"));
    static int num(String k) { return Integer.parseInt(O.get(k)); }
    static final LongAdder came = new LongAdder(), bad = new LongAdder(), done = new LongAdder(), took = new LongAdder();

    static int pay() throws IOException {
        String[] hp = O.get("pay").split(":");
        try (var s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getByName(hp[0]), Integer.parseInt(hp[1])), num("connect")); s.setSoTimeout(num("read"));
            s.getOutputStream().write(("GET /pay HTTP/1.1\r\nHost: " + hp[0] + "\r\nConnection: close\r\n\r\n").getBytes());
            String line = new BufferedReader(new InputStreamReader(s.getInputStream())).readLine();
            if (line == null) throw new EOFException("답 없이 끊김");
            return Integer.parseInt(line.split(" ")[1]);
        }
    }

    public static void main(String[] a) throws Exception {
        for (String x : a) { var kv = x.split("=", 2); O.put(kv[0], kv[1]); }
        var pool = new ThreadPoolExecutor(num("threads"), num("threads"), 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
        var s = HttpServer.create(new InetSocketAddress(8080), 1024);
        s.setExecutor(pool);
        s.createContext("/", x -> {
            long t = System.nanoTime(); came.increment(); int code = 502;
            for (int i = 0; i <= num("retry") && code != 200; i++) try { code = pay(); } catch (IOException e) { code = 502; }
            if (code != 200) bad.increment(); done.increment(); took.add((System.nanoTime() - t) / 1000);
            try { x.sendResponseHeaders(code, -1); } catch (IOException e) { } x.close();
        });
        s.start();
        System.out.println("  초  받음  실패  평균ms  쓰는 자리  줄");
        for (int i = 1; ; i++) {
            Thread.sleep(1000); long n = done.sumThenReset();
            System.out.printf("%4d %5d %5d %7d %7d/%d %5d%n", i, came.sumThenReset(), bad.sumThenReset(), n == 0 ? 0 : took.sumThenReset() / n / 1000, pool.getActiveCount(), num("threads"), pool.getQueue().size());
        }
    }
}
