import java.io.*;
import java.net.*;

/** 받는 쪽이 읽지 않으면 보내는 쪽의 write가 언제 멈추는지 봐요.
 *  server 9200 5   : 연결을 받고 5초 동안 읽지 않다가, 그 뒤에 모두 읽어요
 *  client <IP> 9200 : 16KB씩 계속 보내며, write가 0.2초 넘게 걸리면 알려 줘요 */
public class SlowReader {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("server")) {
            try (var listen = new ServerSocket(Integer.parseInt(a[1])); var s = listen.accept()) {
                System.out.println("서버: 연결을 받았지만 " + a[2] + "초 동안 읽지 않아요");
                Thread.sleep(Integer.parseInt(a[2]) * 1000L);
                System.out.println("서버: 읽기 시작");
                long n = s.getInputStream().transferTo(OutputStream.nullOutputStream());
                System.out.println("서버: 모두 " + n + "바이트를 읽었어요");
            }
            return;
        }
        long total = 16L << 20, sent = 0;                        // 16MiB
        var block = new byte[16 << 10];
        try (var s = new Socket(a[1], Integer.parseInt(a[2]))) {
            long start = System.nanoTime();
            while (sent < total) {
                long t = System.nanoTime();
                s.getOutputStream().write(block);
                long ms = (System.nanoTime() - t) / 1_000_000;
                if (ms > 200) System.out.printf("클라이언트: %,d바이트를 보낸 뒤 write가 %,dms 동안 멈췄어요%n", sent, ms);
                sent += block.length;
            }
            System.out.printf("클라이언트: %,d바이트를 write하는 데 %,dms%n", sent, (System.nanoTime() - start) / 1_000_000);
        }
    }
}
