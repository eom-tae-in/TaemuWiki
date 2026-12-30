import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** 요청 하나를 작은 write 두 번으로 나눠 보내면 응답이 얼마나 늦어지는지 재요.
 *  server            : 9300번에서 줄 단위로 읽고 "ok"로 답해요
 *  client <IP> <모드> : 모드는 split(두 번으로 나눠 write), joined(한 번에 write). 뒤에 nodelay를 붙이면 Nagle을 꺼요 */
public class Nagle {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("server")) {
            try (var listen = new ServerSocket(9300)) {
                while (true) {
                    var s = listen.accept();
                    Thread.ofVirtual().start(() -> {
                        try (s) {
                            var in = new BufferedReader(new InputStreamReader(s.getInputStream()));
                            while (in.readLine() != null) s.getOutputStream().write("ok\n".getBytes());
                        } catch (IOException e) { System.out.println(e.getMessage()); }
                    });
                }
            }
        }
        boolean split = a[2].equals("split"), noDelay = a.length > 3;
        try (var s = new Socket(a[1], 9300)) {
            s.setTcpNoDelay(noDelay);
            var out = s.getOutputStream();
            var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            var line = new StringBuilder();
            long sum = 0;
            for (int i = 0; i < 30; i++) {
                long t = System.nanoTime();
                if (split) { out.write("GET ".getBytes()); out.write("key\n".getBytes()); }
                else out.write("GET key\n".getBytes());
                in.readLine();
                double ms = (System.nanoTime() - t) / 1e6;
                if (i >= 20) { sum += (long) (ms * 1000); line.append("%.1f ".formatted(ms)); }
            }
            System.out.printf("%s, TCP_NODELAY %s: 21~30번째 요청 %s(ms), 평균 %.1fms%n", a[2], noDelay ? "켬" : "끔", line, sum / 10_000.0);
        }
    }
}
