import java.io.IOException;
import java.net.*;
import java.util.*;

/** 출발지 IP를 직접 정하면(bind) 포트를 목적지끼리 나눠 쓰지 못하는 것을 확인해요. 임시 포트가 10개인 컨테이너에서 실행하세요. */
public class BindFirst {
    public static void main(String[] args) throws Exception {
        try (var a = new ServerSocket(8080, 100); var b = new ServerSocket(8081, 100)) {
            System.out.println("출발지를 정하지 않음: 8080으로 " + open(null, 8080) + "개, 8081로 " + open(null, 8081) + "개");
            held.forEach(BindFirst::close);
            Thread.sleep(200);
        }
        try (var a = new ServerSocket(8082, 100); var b = new ServerSocket(8083, 100)) {
            var me = InetAddress.getByName("127.0.0.9");                    // 앞에서 쓴 주소와 섞이지 않게 다른 출발지를 써요
            System.out.println("출발지 IP를 직접 정함: 8082로 " + open(me, 8082) + "개, 8083으로 " + open(me, 8083) + "개");
        }
    }

    static final List<Socket> held = new ArrayList<>();

    static int open(InetAddress local, int port) {
        var to = new InetSocketAddress("127.0.0.1", port);
        int ok = 0;
        String reason = "";
        for (int i = 0; i < 15; i++) {
            var s = new Socket();
            held.add(s);
            try {
                if (local != null) s.bind(new InetSocketAddress(local, 0));       // 0: 포트는 아무거나
                s.connect(to);
                ok++;
            } catch (IOException e) { reason = e.getMessage(); }
        }
        System.out.println("  " + port + "의 실패 이유: " + reason);
        return ok;
    }

    static void close(Socket s) { try { s.close(); } catch (IOException ignored) { } }
}
