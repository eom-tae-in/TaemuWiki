import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;

/**
 * UDP의 성질을 눈으로 보는 작은 프로그램이에요.
 *   java Udp.java recv <포트> <버퍼 크기> [먼저 쉴 시간 ms] [받는 줄 크기]   받은 데이터그램을 하나씩 적어요. 1초 동안 더 없으면 끝나요
 *   java Udp.java send <주소> <포트> <글>...                 글 하나를 데이터그램 하나로, 20ms마다 보내요
 *   java Udp.java size <주소> <포트> <바이트 수>...            그 크기로 보낼 수 있는지 봐요
 *   java Udp.java ask  <주소> <포트> connect|plain           보내고 1초 동안 답을 기다려요
 *   java Udp.java flood <주소> <포트> <개수> <바이트 수>        쉬지 않고 보내요
 */
public class Udp {
    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "recv" -> recv(Integer.parseInt(a[1]), Integer.parseInt(a[2]), a.length > 3 ? Integer.parseInt(a[3]) : 0, a.length > 4 ? Integer.parseInt(a[4]) : 0);
            case "send" -> { try (var s = new DatagramSocket()) { for (int i = 3; i < a.length; i++) { send(s, a[1], a[2], a[i].getBytes(StandardCharsets.UTF_8)); System.out.println("보냄: " + a[i]); Thread.sleep(20); } } }
            case "size" -> { try (var s = new DatagramSocket()) { for (int i = 3; i < a.length; i++) size(s, a[1], a[2], Integer.parseInt(a[i])); } }
            case "ask" -> ask(new InetSocketAddress(a[1], Integer.parseInt(a[2])), a[3].equals("connect"));
            case "flood" -> { try (var s = new DatagramSocket()) { int n = Integer.parseInt(a[3]); var data = new byte[Integer.parseInt(a[4])]; for (int i = 0; i < n; i++) send(s, a[1], a[2], data); System.out.println("send()가 오류 없이 끝난 횟수: " + n); } }
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    static void send(DatagramSocket s, String host, String port, byte[] data) throws IOException {
        s.send(new DatagramPacket(data, data.length, new InetSocketAddress(host, Integer.parseInt(port))));
    }

    static void size(DatagramSocket s, String host, String port, int n) {
        try { send(s, host, port, new byte[n]); System.out.println(n + "바이트: 보냄"); }
        catch (IOException e) { System.out.println(n + "바이트: " + e); }
    }

    static void recv(int port, int size, int sleepMs, int queue) throws Exception {
        try (var s = new DatagramSocket(port)) {
            if (queue > 0) s.setReceiveBufferSize(queue);       // 희망하는 크기예요. 운영체제의 상한(net.core.rmem_max)까지만 커져요
            System.out.println("받는 줄(수신 버퍼) 크기: " + s.getReceiveBufferSize() + "바이트");
            Thread.sleep(sleepMs);                              // 받는 쪽이 바쁜 상황을 흉내 내요
            int count = 0;
            s.setSoTimeout(6000);
            try {
                while (true) {
                    var p = new DatagramPacket(new byte[size], size);
                    s.receive(p);                               // 한 번 부르면 데이터그램 하나예요
                    s.setSoTimeout(1000);                       // 첫 데이터그램은 6초, 그 뒤로는 1초 동안 기다려요
                    if (++count <= 5) System.out.printf("%d번째 receive(): %s:%d에서 %d바이트 \"%s\"%n", count, p.getAddress().getHostAddress(), p.getPort(), p.getLength(), new String(p.getData(), 0, Math.min(20, p.getLength()), StandardCharsets.UTF_8).replace('\0', '.'));
                }
            } catch (SocketTimeoutException e) { System.out.println("받은 데이터그램: " + count + "개"); }
        }
    }

    static void ask(InetSocketAddress to, boolean connect) throws Exception {
        try (var s = new DatagramSocket()) {
            if (connect) s.connect(to);                         // 패킷은 나가지 않아요. 상대 주소를 소켓에 적어 둘 뿐이에요
            s.setSoTimeout(1000);
            long t = System.nanoTime();
            try {
                s.send(new DatagramPacket("PING".getBytes(), 4, to));
                System.out.println("send() 성공");
                s.receive(new DatagramPacket(new byte[100], 100));
                System.out.println("답을 받음");
            } catch (IOException e) { System.out.printf("%.0fms 뒤 %s%n", (System.nanoTime() - t) / 1e6, e); }
        }
    }
}
