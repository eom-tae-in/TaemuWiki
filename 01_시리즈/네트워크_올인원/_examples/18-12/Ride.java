import java.net.Socket;
import java.util.*;

/** GET /bikes/123을 수만 번 보내고, 마지막 2,000번이 구간마다 쓴 시간의 가운데 값을 봐요 */
class Ride {
    public static void main(String[] args) throws Exception {
        var ask = "GET /bikes/123 HTTP/1.1\r\nHost: a\r\n\r\n".getBytes();
        var spent = new ArrayList<long[]>();
        var b = new byte[4_096];
        for (int i = 0; i < 40_000;) {
            try (var s = new Socket("127.0.0.1", 8080)) {
                s.setTcpNoDelay(true);
                for (int j = 0; j < 100; j++, i++) {                    // Tomcat은 연결 하나에 100번까지 답해요
                    long t0 = System.nanoTime();
                    s.getOutputStream().write(ask);
                    int n = s.getInputStream().read(b);
                    long t4 = System.nanoTime();
                    String r = new String(b, 0, n), key = "X-Times: ";
                    int at = r.indexOf(key) + key.length();
                    var t = r.substring(at, r.indexOf("\r\n", at)).split(" ");  // 필터, 인터셉터, 컨트롤러
                    long f = Long.parseLong(t[0]), p = Long.parseLong(t[1]), c = Long.parseLong(t[2]);
                    if (i >= 38_000 && j > 0) spent.add(new long[] { f - t0, p - f, c - p, t4 - c, t4 - t0 });
                }
            }
        }
        String[] name = { "보내서 필터까지", "필터에서 인터셉터까지", "인터셉터에서 컨트롤러까지", "컨트롤러에서 답을 받기까지", "모두" };
        for (int k = 0; k < 5; k++) {
            int kk = k;
            var v = spent.stream().mapToLong(x -> x[kk]).sorted().toArray();
            System.out.printf("%6.1fµs  %s%n", v[v.length / 2] / 1000.0, name[k]);
        }
    }
}
