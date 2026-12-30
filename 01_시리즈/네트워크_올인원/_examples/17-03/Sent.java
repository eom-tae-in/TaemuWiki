import java.net.*;

/** 보냈다는 것과 받았다는 것은 달라요. 서버가 한 글자도 안 읽고 죽는데도 write는 성공해요 */
class Sent {
    public static void main(String[] args) throws Exception {
        var door = new ServerSocket(8080);
        try (var mina = new Socket("127.0.0.1", 8080)) {
            Socket guest = door.accept();
            for (int i = 1; i <= 3; i++) { mina.getOutputStream().write(("주문 " + i).getBytes()); System.out.println("주문 " + i + " write 성공"); }
            Thread.sleep(100);
            System.out.println("서버의 커널에 도착: " + guest.getInputStream().available() + "바이트, 앱이 읽은 것: 0바이트");
            guest.setSoLinger(true, 0); guest.close();     // 서버가 갑자기 죽은 것과 같은 상황이에요(RST)
            Thread.sleep(100);
            try { mina.getInputStream().read(); } catch (Exception e) { System.out.println("답을 기다리다 알게 됨: " + e.getMessage()); }
        }
    }
}
