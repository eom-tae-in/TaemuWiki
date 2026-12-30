import java.io.IOException;
import java.net.*;
import java.util.*;

/** 임시 포트가 10개뿐일 때 무슨 일이 생기는지 봐요. ip_local_port_range를 40000-40009로 줄인 컨테이너에서 실행하세요. */
public class Exhaust {
    public static void main(String[] args) throws Exception {
        try (var a = new ServerSocket(8080, 100); var b = new ServerSocket(8081, 100)) {
            accept(a); accept(b);
            var toA = open("127.0.0.1", 8080, 15);
            var toB = open("127.0.0.1", 8081, 15);
            var toOtherIp = open("127.0.0.2", 8080, 15);
            System.out.println("같은 포트로 새 서버 켜기: " + listen(40003));
            for (var list : List.of(toA, toB, toOtherIp)) for (Socket s : list) s.close();
        }
        try (var c = new ServerSocket(8082, 100)) {                       // 위의 뒷정리와 섞이지 않게 새 목적지를 써요
            accept(c);
            int ok = 0, fail = 0;
            long until = System.nanoTime() + 3_000_000_000L;
            while (System.nanoTime() < until) {                            // 열고 바로 닫기를 3초 동안 되풀이해요
                try { new Socket("127.0.0.1", 8082).close(); ok++; } catch (IOException e) { fail++; Thread.sleep(10); }
            }
            System.out.printf("열고 닫기를 3초 되풀이: 성공 %d, 실패 %d%n", ok, fail);
        }
    }

    static List<Socket> open(String ip, int port, int count) {
        var held = new ArrayList<Socket>();
        String reason = "";
        for (int i = 0; i < count; i++) try { held.add(new Socket(ip, port)); } catch (IOException e) { reason = e.toString(); }
        var ports = held.stream().map(Socket::getLocalPort).sorted().toList();
        System.out.printf("%s:%d 로 %d번 시도 -> 성공 %d %s %s%n", ip, port, count, held.size(), ports, reason);
        return held;
    }

    static String listen(int port) {
        try (var s = new ServerSocket(port)) { return "성공"; } catch (IOException e) { return port + " " + e.getMessage(); }
    }

    static void accept(ServerSocket s) {
        Thread.ofVirtual().start(() -> { try { while (true) { var c = s.accept(); Thread.ofVirtual().start(() -> { try (c) { c.getInputStream().read(); } catch (IOException ignored) { } }); } } catch (IOException ignored) { } });
    }
}
