import java.net.*;

/** 자바의 accept와 read가 어떤 시스템 콜이 되는지 strace로 봐요.  Calls.java plain|timeout|virtual */
class Calls {
    public static void main(String[] args) throws Exception {
        Runnable job = () -> {
            try (var door = new ServerSocket(8080); var guest = new Socket("127.0.0.1", 8080); var shop = door.accept()) {
                if (args[0].equals("timeout")) shop.setSoTimeout(500);
                Thread.ofPlatform().start(() -> { try { Thread.sleep(200); guest.getOutputStream().write('!'); } catch (Exception e) { } });
                shop.getInputStream().read();                              // 200ms쯤 기다려요
            } catch (Exception e) { System.out.println(e); }
        };
        (args[0].equals("virtual") ? Thread.ofVirtual() : Thread.ofPlatform()).start(job).join();
    }
}
