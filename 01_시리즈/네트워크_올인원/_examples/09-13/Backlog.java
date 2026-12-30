import java.net.*;
import java.util.*;

/** accept를 부르지 않는 서버에 연결을 여러 개 걸어, Accept Queue가 차면 어떻게 되는지 봐요. 사용: Backlog <backlog> <연결 수> */
public class Backlog {
    public static void main(String[] a) throws Exception {
        int backlog = Integer.parseInt(a[0]), n = Integer.parseInt(a[1]);
        var lo = InetAddress.getLoopbackAddress();
        try (var listen = new ServerSocket(9400, backlog, lo)) {
            var open = new ArrayList<Socket>();
            for (int i = 1; i <= n; i++) {
                var s = new Socket();
                long t = System.nanoTime();
                String result;
                try { s.connect(new InetSocketAddress(lo, 9400), 1500); result = "연결 성공"; open.add(s); }
                catch (SocketTimeoutException e) { result = "실패: " + e.getMessage(); s.close(); }
                System.out.printf("%d번째: %s (%dms)%n", i, result, (System.nanoTime() - t) / 1_000_000);
            }
            System.out.println(ss("-lnt"));
            System.out.println("이제 accept를 두 번 불러 자리를 비워요");
            listen.accept(); listen.accept();
            var s = new Socket();
            s.connect(new InetSocketAddress(lo, 9400), 1500);
            System.out.println("다시 연결 성공");
        }
    }
    static String ss(String opt) {
        try { return new String(new ProcessBuilder("sh", "-c", "ss " + opt + " 'sport = :9400' 2>/dev/null").start().getInputStream().readAllBytes()).strip(); }
        catch (Exception e) { return "(이 컨테이너에는 ss가 없어요)"; }
    }
}
