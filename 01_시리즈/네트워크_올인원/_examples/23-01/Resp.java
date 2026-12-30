import java.io.*;
import java.net.Socket;

/** Redis에 보내고 받는 바이트를 그대로 보여 줘요.  java Resp.java "SET bike:7 빌려줌" "GET bike:7" */
class Resp {
    static String show(byte[] b, int n) { return new String(b, 0, n, java.nio.charset.StandardCharsets.UTF_8).replace("\r\n", "\\r\\n"); }
    public static void main(String[] a) throws Exception {
        try (var s = new Socket("10.0.20.30", 6379)) {
            s.setTcpNoDelay(true); var buf = new byte[65536];
            for (String line : a) {
                var out = new ByteArrayOutputStream(); var words = line.split(" ");
                out.write(("*" + words.length + "\r\n").getBytes());                       // 낱말의 수
                for (String w : words) { byte[] b = w.getBytes("UTF-8");
                    out.write(("$" + b.length + "\r\n").getBytes()); out.write(b); out.write("\r\n".getBytes()); }   // 낱말마다 바이트 수와 내용
                System.out.println("보냄 " + show(out.toByteArray(), out.size()));
                s.getOutputStream().write(out.toByteArray());
                int n = s.getInputStream().read(buf); String in = show(buf, n); System.out.println("받음 " + (in.length() > 100 ? in.substring(0, 100) + " …" : in));
            }
        }
    }
}
