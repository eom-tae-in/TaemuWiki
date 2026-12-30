import java.net.*;
import java.nio.file.*;

/** DNS 서버 앞에 서서, 받은 질문을 정해진 시간만큼 붙들었다가 넘겨요 (먼 서버 흉내).
 *  java Slow.java <지연 ms>    지연은 /tmp/delay 파일로 실행 중에 바꿔요. -1이면 버려요 */
public class Slow {
    static final InetAddress ME = InetAddress.getLoopbackAddress();

    static long delay() throws Exception {
        return Long.parseLong(Files.readString(Path.of("/tmp/delay")).trim());
    }

    public static void main(String[] args) throws Exception {
        Files.writeString(Path.of("/tmp/delay"), args[0]);
        Thread.ofVirtual().start(Slow::tcp);
        var front = new DatagramSocket(53);
        while (true) {
            var ask = new DatagramPacket(new byte[4096], 4096);
            front.receive(ask);
            Thread.ofVirtual().start(() -> {
                try (var back = new DatagramSocket()) {
                    long wait = delay();
                    if (wait < 0) return;                      // 버려요
                    Thread.sleep(wait);
                    back.setSoTimeout(5000);
                    back.send(new DatagramPacket(ask.getData(), ask.getLength(), ME, 5300));
                    var reply = new DatagramPacket(new byte[65535], 65535);
                    back.receive(reply);
                    front.send(new DatagramPacket(reply.getData(), reply.getLength(),
                            ask.getSocketAddress()));
                } catch (Exception e) {
                    System.out.println("답을 못 돌려줬어요: " + e);
                }
            });
        }
    }

    /** 답이 커서 TCP로 물을 때도 똑같이 늦춰요 */
    static void tcp() {
        try (var door = new ServerSocket(53)) {
            while (true) {
                var in = door.accept();
                Thread.ofVirtual().start(() -> {
                    try (in; var out = new Socket(ME, 5300)) {
                        long wait = delay();
                        if (wait < 0) return;
                        Thread.sleep(wait);
                        Thread.ofVirtual().start(() -> pour(in, out));
                        pour(out, in);
                    } catch (Exception e) {
                        System.out.println("TCP 연결을 못 이었어요: " + e);
                    }
                });
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static void pour(Socket from, Socket to) {
        try {
            from.getInputStream().transferTo(to.getOutputStream());
            to.shutdownOutput();
        } catch (Exception e) {
            // 한쪽이 먼저 닫은 것뿐이에요
        }
    }
}
