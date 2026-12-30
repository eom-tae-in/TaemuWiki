import java.net.*;

/** java Lossy.java 20    받은 질문을 172.28.62.53에 넘기는데, 20번에 한 번은 버려요 */
public class Lossy {
    public static void main(String[] args) throws Exception {
        int every = Integer.parseInt(args[0]), count = 0;
        var resolver = new InetSocketAddress("172.28.62.53", 53);
        try (var front = new DatagramSocket(53)) {
            while (true) {
                var question = new DatagramPacket(new byte[1500], 1500);
                front.receive(question);
                if (++count % every == 0) continue;          // 잃어버림
                Thread.ofVirtual().start(() -> {
                    try (var back = new DatagramSocket()) {
                        back.setSoTimeout(4000);
                        back.send(new DatagramPacket(question.getData(), question.getLength(), resolver));
                        var answer = new DatagramPacket(new byte[4096], 4096);
                        back.receive(answer);
                        front.send(new DatagramPacket(answer.getData(), answer.getLength(), question.getSocketAddress()));
                    } catch (java.io.IOException e) { System.out.println(e); }
                });
            }
        }
    }
}
