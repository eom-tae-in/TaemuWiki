import java.io.*;
import java.net.*;

/** RST가 생기는 상황과 자바의 예외를 짝지어요. 모두 127.0.0.1에서 해요. */
public class Resets {
    interface Peer { void run(Socket s) throws Exception; }

    static Socket connect(Peer peer) throws Exception {
        var listen = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread.ofPlatform().daemon().start(() -> { try (listen) { peer.run(listen.accept()); } catch (Exception e) { System.out.println("   서버 쪽: " + e); } });
        return new Socket(listen.getInetAddress(), listen.getLocalPort());
    }

    static void step(String what, Peer action, Socket s) {
        long t = System.nanoTime();
        try { action.run(s); System.out.printf("   %s: 정상%n", what); }
        catch (Exception e) { System.out.printf("   %s: %s: %s (%dms)%n", what, e.getClass().getSimpleName(), e.getMessage(), (System.nanoTime() - t) / 1_000_000); }
    }

    static final Peer READ = s -> { int n = s.getInputStream().read(new byte[100]); if (n < 0) throw new EOFException("read가 -1, 곧 상대가 정상적으로 끝냄"); };
    static final Peer WRITE = s -> s.getOutputStream().write(new byte[10]);

    public static void main(String[] args) throws Exception {
        System.out.println("1. 아무도 듣지 않는 포트에 연결");
        int free; try (var x = new ServerSocket(0)) { free = x.getLocalPort(); }
        step("connect", s -> s.connect(new InetSocketAddress("127.0.0.1", free), 1000), new Socket());

        System.out.println("2. 상대가 받은 데이터를 읽지 않고 닫음");
        var s = connect(p -> { Thread.sleep(200); p.close(); });
        step("write", WRITE, s); Thread.sleep(400); step("read", READ, s);

        System.out.println("3. 상대가 SO_LINGER 0으로 닫음");
        s = connect(p -> { p.setSoLinger(true, 0); p.close(); });
        Thread.sleep(200); step("read", READ, s);

        System.out.println("4. 상대가 정상적으로 닫은 뒤에 계속 씀");
        s = connect(Socket::close);
        Thread.sleep(200); step("첫 번째 write", WRITE, s); Thread.sleep(200); step("두 번째 write", WRITE, s); step("read", READ, s);

        System.out.println("5. 상대가 살아 있지만 답하지 않음");
        s = connect(p -> Thread.sleep(10_000));
        s.setSoTimeout(500); step("read", READ, s);

        System.out.println("6. 내가 닫은 소켓을 씀");
        s = connect(p -> Thread.sleep(10_000)); s.close(); step("write", WRITE, s);
    }
}
