import java.io.*;
import java.net.*;

/** 받은 것을 그대로 돌려주는 서버. 손님마다 가상 스레드 하나를 써요 */
class Echo {
    public static void main(String[] args) throws IOException {
        try (var door = new ServerSocket(8080, 100)) {
            while (true) {
                Socket guest = door.accept();
                Thread.startVirtualThread(() -> serve(guest));
            }
        }
    }
    static void serve(Socket guest) {
        try (guest) {
            guest.setSoTimeout(5000);
            byte[] b = new byte[8192]; int n;
            while ((n = guest.getInputStream().read(b)) != -1) guest.getOutputStream().write(b, 0, n);
        } catch (IOException e) { System.out.println("손님과 끊김: " + e.getMessage()); }
    }
}
