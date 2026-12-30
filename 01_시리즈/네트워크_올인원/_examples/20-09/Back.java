import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/** 요청마다 1초를 쉬었다 답하는 서버. 가상 스레드라 수천 개가 겹쳐도 돼요.  java Back.java 포트 */
class Back {
    static void talk(Socket s) {
        try (s) {
            s.setTcpNoDelay(true);
            var in = new BufferedReader(new InputStreamReader(s.getInputStream()));
            for (String first; (first = in.readLine()) != null; ) {
                while (!in.readLine().isEmpty()) { }
                if (first.contains("/slow")) Thread.sleep(1000);
                String me = InetAddress.getLocalHost().getHostName() + "\n";
                s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: " + me.length() + "\r\n\r\n" + me).getBytes());
            }
        } catch (IOException | InterruptedException | NullPointerException e) { }
    }

    void main(String[] a) throws IOException {
        var door = new ServerSocket(Integer.parseInt(a[0]), 4096);
        while (true) { var s = door.accept(); Thread.startVirtualThread(() -> talk(s)); }
    }
}
