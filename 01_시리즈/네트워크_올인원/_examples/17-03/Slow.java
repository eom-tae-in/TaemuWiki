import java.net.*;

/** 읽는 쪽이 느리면 write가 언제부터 느려지는지 봐요. 버퍼는 양쪽 모두 100,000으로 정해요 */
class Slow {
    public static void main(String[] args) throws Exception {
        var door = new ServerSocket(); door.setReceiveBufferSize(100_000); door.bind(new InetSocketAddress(8080));
        var mina = new Socket(); mina.setSendBufferSize(100_000); mina.connect(new InetSocketAddress("127.0.0.1", 8080));
        var guest = door.accept(); byte[] piece = new byte[50_000];
        Thread.ofVirtual().start(() -> { try { while (true) { Thread.sleep(100); guest.getInputStream().readNBytes(50_000); } } catch (Exception e) { } });
        for (int i = 1; i <= 12; i++) {
            long t = System.nanoTime(); mina.getOutputStream().write(piece);
            System.out.printf("%2d번째 50,000바이트 write  %3dms%n", i, (System.nanoTime() - t) / 1_000_000);
        }
    }
}
