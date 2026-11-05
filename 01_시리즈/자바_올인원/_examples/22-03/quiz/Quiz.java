import java.net.*;
import java.util.List;

public class Quiz {
    public static void main(String[] args) throws Exception {
        InetAddress lo = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket server = new DatagramSocket(new InetSocketAddress(lo, 0)); DatagramSocket client = new DatagramSocket()) {
            for (String m : List.of("hello", "abcdefg", "xy"))
                client.send(new DatagramPacket(m.getBytes(), m.length(), lo, server.getLocalPort()));

            DatagramPacket p = new DatagramPacket(new byte[8], 8);
            StringBuilder got = new StringBuilder();
            for (int i = 0; i < 3; i++) {
                server.receive(p);
                got.append(new String(p.getData(), 0, p.getLength())).append('|');
            }
            System.out.println(got + " " + p.getLength());
            System.out.println(new String(p.getData()).trim());

            String word = "안녕";
            client.send(new DatagramPacket(word.getBytes(), word.length(), lo, server.getLocalPort()));
            DatagramPacket q = new DatagramPacket(new byte[16], 16);
            server.receive(q);
            System.out.println(word.length() + " " + word.getBytes().length + " " + q.getLength());
        }
    }
}
