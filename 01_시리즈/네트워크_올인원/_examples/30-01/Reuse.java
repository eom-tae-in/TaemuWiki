import java.io.*;
import java.net.*;

/** 연결 하나를 맺어 요청을 보내고, 쉬었다가 같은 연결로 또 보내요. java Reuse 주소 포트 쉬는ms [번수=2] */
class Reuse {
    public static void main(String[] a) throws Exception {
        try (var s = new Socket(a[0], Integer.parseInt(a[1]))) {
            s.setSoTimeout(3000); var in = new BufferedInputStream(s.getInputStream()); var out = s.getOutputStream();
            for (int i = 1; i <= (a.length > 3 ? Integer.parseInt(a[3]) : 2); i++) {
                if (i > 1) Thread.sleep(Integer.parseInt(a[2]));
                String step = "보내기";
                try {
                    out.write(("GET / HTTP/1.1\r\nHost: " + a[0] + "\r\n\r\n").getBytes()); System.out.println(i + "번째 보내기: 됨"); step = "받기";
                    var b = new byte[4096]; int n = in.read(b);
                    System.out.println(i + "번째 받기: " + (n < 0 ? "상대가 닫음(-1)" : new String(b, 0, n).lines().findFirst().get()));
                } catch (IOException e) { System.out.println(i + "번째 " + step + ": " + e); }
            }
        }
    }
}
