import java.net.*;
import java.util.*;

/** 서버의 소켓은 연결마다 하나씩 생기지만, 서버 쪽 포트는 모두 같다는 것을 확인해요. */
public class SocketPairs {
    public static void main(String[] args) throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {   // 0: 비어 있는 포트를 골라 주세요
            int port = listener.getLocalPort();
            System.out.println("듣는 소켓          " + listener.getLocalSocketAddress());
            List<Socket> all = new ArrayList<>();
            for (int i = 1; i <= 3; i++) {
                Socket client = new Socket(InetAddress.getLoopbackAddress(), port);
                Socket server = listener.accept();                                             // 연결마다 새 소켓이 나와요
                System.out.printf("연결 %d  서버 쪽 소켓 %s <- %s   클라이언트 쪽 소켓 %s -> %s%n", i,
                        server.getLocalSocketAddress(), server.getRemoteSocketAddress(),
                        client.getLocalSocketAddress(), client.getRemoteSocketAddress());
                all.add(client);
                all.add(server);
            }
            System.out.println("듣는 소켓은 그대로 " + listener.getLocalSocketAddress() + ", 닫혔나요? " + listener.isClosed());
            for (Socket s : all) s.close();
        }
    }
}
