import java.io.*;
import java.net.*;

/** 메시지 10개를 20ms마다 보내요. 도중에 패킷 하나가 사라지면 뒤 메시지가 언제 도착하는지 봐요.
 *  server          : 9500번에서 받아 메시지마다 걸린 시간을 적어요
 *  client <IP> <연결 수> : 연결 1개에 모두 보내거나, 2개에 번갈아 보내요 */
public class HolBlocking {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("server")) {
            try (var listen = new ServerSocket(9500)) {
                while (true) {
                    var s = listen.accept();
                    Thread.ofVirtual().start(() -> {
                        try (s; var in = new DataInputStream(new BufferedInputStream(s.getInputStream()))) {
                            while (true) {
                                int no = in.readInt(); long sent = in.readLong();
                                System.out.printf("메시지 %2d: %dms 걸림%n", no, System.currentTimeMillis() - sent);   // 두 컨테이너의 시계가 같아서 뺄 수 있어요
                            }
                        } catch (EOFException e) { /* 끝 */ } catch (IOException e) { System.out.println(e); }
                    });
                }
            }
        }
        int n = Integer.parseInt(a[2]);
        var socks = new Socket[n]; var outs = new DataOutputStream[n];
        for (int i = 0; i < n; i++) { socks[i] = new Socket(a[1], 9500); socks[i].setTcpNoDelay(true); outs[i] = new DataOutputStream(new BufferedOutputStream(socks[i].getOutputStream())); }
        Thread.sleep(500);
        for (int no = 1; no <= 10; no++) {
            if (no == 3) dropNext();                                   // 3번 메시지의 패킷을 잃게 해요
            var out = outs[no % n];
            out.writeInt(no); out.writeLong(System.currentTimeMillis()); out.flush();
            Thread.sleep(20);
        }
        Thread.sleep(500);
        for (var s : socks) s.close();
    }
    static void dropNext() throws IOException {
        try (var s = new Socket("172.28.60.2", 7777)) { s.getOutputStream().write("dropdata 1\n".getBytes()); s.shutdownOutput(); s.getInputStream().readAllBytes(); }
    }
}
