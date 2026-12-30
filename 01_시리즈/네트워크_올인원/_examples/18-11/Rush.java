import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.LongAdder;

/** 종료하는 동안의 손님이에요.
 *  Rush.java new  끊을때까지ms   50ms마다 새 연결로 /slow?ms=300을 부탁해요. 정한 시간이 지나면 로드밸런서가 안 셈이라 그만 보내요
 *  Rush.java keep 끊을때까지ms   연결 하나를 계속 쓰며 /who를 50ms마다 부탁해요 */
class Rush {
    public static void main(String[] a) throws Exception {
        long end = System.nanoTime() + Long.parseLong(a[1]) * 1_000_000;
        var result = new TreeMap<String, LongAdder>();
        var all = new ArrayList<Thread>();
        if (a[0].equals("new"))
            for (; System.nanoTime() < end; Thread.sleep(50)) all.add(Thread.startVirtualThread(() -> count(result, one())));
        else keep(result, end);
        for (var t : all) t.join();
        result.forEach((k, v) -> System.out.println(k + " " + v + "건"));
    }

    static String one() {
        try (var s = new Socket("127.0.0.1", 8080)) {
            s.getOutputStream().write("GET /slow?ms=300 HTTP/1.1\r\nHost: a\r\nConnection: close\r\n\r\n".getBytes());
            String r = new String(s.getInputStream().readAllBytes());
            return r.isEmpty() ? "답 없이 끊김" : r.lines().findFirst().orElse("");
        } catch (ConnectException e) { return "연결 거부"; }
        catch (IOException e) { return e.getMessage(); }
    }

    /** 답에 Connection: close가 오면 그 연결은 그만 써요. */
    static void keep(Map<String, LongAdder> result, long end) throws Exception {
        try (var s = new Socket("127.0.0.1", 8080)) {
            var in = s.getInputStream(); var b = new byte[4_096];
            while (System.nanoTime() < end) {
                s.getOutputStream().write("GET /who HTTP/1.1\r\nHost: a\r\n\r\n".getBytes());
                int n = in.read(b);
                if (n < 0) { count(result, "부탁한 뒤에 답 없이 끊김"); return; }
                String r = new String(b, 0, n);
                boolean bye = r.toLowerCase().contains("connection: close");
                count(result, r.lines().findFirst().orElse("") + (bye ? " + Connection: close" : ""));
                if (bye) return;
                Thread.sleep(50);
            }
        } catch (IOException e) { count(result, e.getClass().getSimpleName() + " " + e.getMessage()); }
    }

    static synchronized void count(Map<String, LongAdder> m, String k) { m.computeIfAbsent(k, x -> new LongAdder()).increment(); }
}
