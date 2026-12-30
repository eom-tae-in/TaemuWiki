import java.net.*;
import jdk.net.ExtendedSocketOptions;

/** 선이 끊긴 연결을 keepalive가 얼마 만에 알아채는지 재요. 사용: KeepAlive <IP> <포트> on|off [읽기 제한 초] */
public class KeepAlive {
    public static void main(String[] a) throws Exception {
        try (var s = new Socket(a[0], Integer.parseInt(a[1]))) {
            if (a[2].equals("on")) {
                s.setKeepAlive(true);
                s.setOption(ExtendedSocketOptions.TCP_KEEPIDLE, 5);        // 5초 동안 조용하면 확인을 시작해요
                s.setOption(ExtendedSocketOptions.TCP_KEEPINTERVAL, 2);    // 2초마다 다시 물어요
                s.setOption(ExtendedSocketOptions.TCP_KEEPCOUNT, 3);       // 3번 답이 없으면 끊어요
            }
            if (a.length > 3) s.setSoTimeout(Integer.parseInt(a[3]) * 1000);
            System.out.println("연결했어요. 상대가 말하기를 기다려요. keepalive " + a[2]);
            long t = System.nanoTime();
            try { System.out.println("read " + s.getInputStream().read()); }
            catch (Exception e) { System.out.printf("%.1f초 뒤 %s: %s%n", (System.nanoTime() - t) / 1e9, e.getClass().getSimpleName(), e.getMessage()); }
        }
    }
}
