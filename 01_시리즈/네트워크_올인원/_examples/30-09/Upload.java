import java.io.*;
import java.net.*;

/** 큰 것을 올리다가 상대가 먼저 닫으면. java Upload.java 주소 포트 [MB=20] */
class Upload {
    public static void main(String[] a) throws Exception {
        int mb = a.length > 2 ? Integer.parseInt(a[2]) : 20; int sent = 0;
        try (var s = new Socket(a[0], Integer.parseInt(a[1]))) {
            s.setSoTimeout(3000); var out = s.getOutputStream();
            out.write(("POST / HTTP/1.1\r\nHost: x\r\nContent-Length: " + mb * 1024 * 1024 + "\r\n\r\n").getBytes());
            try { for (; sent < mb * 16; sent++) out.write(new byte[64 * 1024]); System.out.println("다 보냈어요"); }
            catch (IOException e) { System.out.println(sent * 64 + "KB에서 멈춤: " + e); }
            try { System.out.println("상대의 답: " + new BufferedReader(new InputStreamReader(s.getInputStream())).readLine()); }
            catch (IOException e) { System.out.println("상대의 답: 못 읽음, " + e); }
        }
    }
}
