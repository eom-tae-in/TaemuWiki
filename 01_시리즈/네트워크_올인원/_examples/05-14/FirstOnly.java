import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

/** 이름 하나에 주소가 둘이고 첫 주소가 죽었을 때, 기본 소켓과 차례로 시도하는 코드를 비교해요. */
public class FirstOnly {
    public static void main(String[] args) throws Exception {
        String host = args[0];
        int port = Integer.parseInt(args[1]);
        for (InetAddress a : InetAddress.getAllByName(host)) System.out.println("주소: " + a.getHostAddress());

        try (Socket s = new Socket(host, port)) {
            System.out.println("new Socket:   연결됨 " + s.getInetAddress().getHostAddress());
        } catch (IOException e) {
            System.out.println("new Socket:   " + e.getMessage());
        }
        try (Socket s = connect(host, port, 2000)) {
            System.out.println("차례로 시도:  연결됨 " + s.getInetAddress().getHostAddress());
        }
    }

    static Socket connect(String host, int port, int timeoutMillis) throws IOException {
        IOException last = null;
        for (InetAddress address : InetAddress.getAllByName(host)) {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(address, port), timeoutMillis);
                return socket;
            } catch (IOException e) {
                socket.close();
                if (last != null) e.addSuppressed(last);
                last = e;                       // 다음 주소로 넘어가요
            }
        }
        throw last;                             // 주소가 없으면 getAllByName이 먼저 예외를 던져요
    }
}
