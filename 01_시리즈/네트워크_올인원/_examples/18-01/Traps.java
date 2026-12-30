import java.io.*;
import java.net.*;

/** java.net을 처음 쓸 때 걸리는 것 네 가지 */
class Traps {
    public static void main(String[] args) throws Exception {
        try (var door = new ServerSocket(0); var guest = new Socket("127.0.0.1", door.getLocalPort()); var shop = door.accept()) {
            guest.setSoTimeout(300);                                                        // 300ms까지만 기다려요
            var out = new BufferedOutputStream(shop.getOutputStream()); var in = guest.getInputStream();

            out.write("hello".getBytes());
            try { in.read(); } catch (SocketTimeoutException e) { System.out.println("flush 안 함     " + e.getMessage()); }
            out.flush();
            System.out.println("flush 뒤         " + new String(in.readNBytes(5)) + " (시간 초과 뒤에도 같은 소켓을 써요)");

            var writer = new PrintWriter(guest.getOutputStream(), true); shop.setSoLinger(true, 0); shop.close(); Thread.sleep(100);      // 가게가 확 끊어요
            writer.println("order"); writer.println("order");
            System.out.println("PrintWriter      예외 없음, checkError() = " + writer.checkError());
        }
        try (var post = new DatagramSocket(0, InetAddress.getLoopbackAddress()); var me = new DatagramSocket()) {
            byte[] letter = "bike-123 is sold out".getBytes();
            me.send(new DatagramPacket(letter, letter.length, post.getLocalSocketAddress()));
            var box = new DatagramPacket(new byte[10], 10); post.receive(box);
            System.out.println("작은 상자로 받기   보낸 " + letter.length + "바이트, 받은 " + box.getLength() + "바이트: " + new String(box.getData(), 0, box.getLength()));
        }
    }
}
