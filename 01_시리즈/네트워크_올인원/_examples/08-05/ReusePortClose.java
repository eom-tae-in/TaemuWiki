import java.io.IOException;
import java.net.*;
import java.nio.channels.*;
import java.util.*;

/** SO_REUSEPORT로 함께 듣던 소켓 하나를 닫으면, 그 줄에서 기다리던 연결이 어떻게 되는지 봐요. */
public class ReusePortClose {
    public static void main(String[] args) throws Exception {
        var a = listen();
        var b = listen();
        var clients = new ArrayList<Socket>();
        for (int i = 0; i < 200; i++) clients.add(new Socket("127.0.0.1", 18080));    // 아무도 accept하지 않아 커널의 줄에 서 있어요
        b.close();                                                                      // 프로세스 하나가 재시작한 상황이에요
        Thread.sleep(100);
        int alive = 0, reset = 0;
        for (Socket c : clients) {
            c.setSoTimeout(5);
            try { c.getInputStream().read(); } catch (SocketTimeoutException e) { alive++; } catch (IOException e) { reset++; }
            c.close();
        }
        a.close();
        System.out.printf("연결 %d개 중 살아 있는 것 %d개, 끊긴 것(RST) %d개%n", clients.size(), alive, reset);
    }

    static ServerSocketChannel listen() throws IOException {
        return ServerSocketChannel.open().setOption(StandardSocketOptions.SO_REUSEPORT, true).bind(new InetSocketAddress("127.0.0.1", 18080), 1024);
    }
}
