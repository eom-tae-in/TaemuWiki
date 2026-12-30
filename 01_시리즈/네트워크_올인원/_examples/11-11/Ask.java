import java.net.*;

/** java Ask.java <이름> [횟수]    자바가 이름을 찾은 결과와 걸린 시간을 보여 줘요 */
public class Ask {
    public static void main(String[] args) {
        java.security.Security.setProperty("networkaddress.cache.ttl", "0");
        java.security.Security.setProperty("networkaddress.cache.negative.ttl", "0");
        int times = args.length > 1 ? Integer.parseInt(args[1]) : 1, slow = 0;
        for (int i = 0; i < times; i++) {
            long start = System.nanoTime();
            String result;
            try { result = InetAddress.getByName(args[0]).getHostAddress(); }
            catch (UnknownHostException e) { result = e.getMessage(); }
            long ms = (System.nanoTime() - start) / 1_000_000;
            if (times == 1) System.out.printf("%,6dms  %s%n", ms, result);
            else if (ms >= 500) { slow++; System.out.printf("%d번째  %,dms  %s%n", i + 1, ms, result); }
        }
        if (times > 1) System.out.printf("%d번 중 느린 것 %d번%n", times, slow);
    }
}
