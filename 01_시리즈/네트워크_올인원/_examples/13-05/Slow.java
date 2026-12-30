import java.io.ByteArrayOutputStream;
import java.net.*;
import java.util.concurrent.*;

/**
 * 먼 서버 흉내: 받은 것을 한쪽 길마다 25ms 늦춰 web으로 넘겨요. 왕복이면 50ms예요.
 * 443은 그대로, 444는 암호 목록을 한 칸 고쳐서, 445는 손님의 첫 묶음을 녹화했다가 1초 뒤 한 번 더 보내요.
 */
public class Slow {
    static final int WAY = 25;                                       // 한쪽 길에 걸리는 밀리초
    static final String WEB = "172.28.69.20";
    enum Do { PASS, WEAKEN, REPLAY }

    public static void main(String[] a) {
        Thread.startVirtualThread(() -> open(444, Do.WEAKEN));
        Thread.startVirtualThread(() -> open(445, Do.REPLAY));
        System.out.println("준비됨");
        open(443, Do.PASS);
    }

    static void open(int port, Do what) {
        try (var door = new ServerSocket(port)) {
            while (true) {
                Socket near = door.accept(), far = new Socket(WEB, 443);
                near.setTcpNoDelay(true); far.setTcpNoDelay(true);
                pass(near, far, what); pass(far, near, Do.PASS);
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    record Piece(long when, byte[] data) {}

    /** from에서 읽은 조각을 읽은 때부터 WAY 뒤에 to로 써요. 읽는 쪽과 쓰는 쪽이 따로라 조각끼리 막지 않아요. */
    static void pass(Socket from, Socket to, Do what) {
        var queue = new LinkedBlockingQueue<Piece>();
        Thread.startVirtualThread(() -> {
            var buf = new byte[65536];
            var tape = new ByteArrayOutputStream();
            long start = System.nanoTime();
            try {
                boolean first = true;
                for (int n; (n = from.getInputStream().read(buf)) >= 0; first = false) {
                    if (first && what == Do.WEAKEN) weaken(buf);
                    if (what == Do.REPLAY && System.nanoTime() - start < 40_000_000L) tape.write(buf, 0, n);     // 서버의 답이 오기 전의 것만
                    queue.add(new Piece(System.nanoTime(), java.util.Arrays.copyOf(buf, n)));
                }
            } catch (Exception gone) { /* 상대가 끊음 */ }
            queue.add(new Piece(System.nanoTime(), null));
            if (what == Do.REPLAY) again(tape.toByteArray());
        });
        Thread.startVirtualThread(() -> {
            try {
                while (true) {
                    var p = queue.take();
                    TimeUnit.NANOSECONDS.sleep(p.when + WAY * 1_000_000L - System.nanoTime());
                    if (p.data == null) { to.shutdownOutput(); return; }
                    to.getOutputStream().write(p.data);
                }
            } catch (Exception gone) { /* 상대가 끊음 */ }
        });
    }

    /** AES-256을 뜻하는 번호를 AES-128로: TLS 1.2는 c02c에서 c02b로, 1.3은 1302에서 1301로 */
    static void weaken(byte[] b) {
        for (int i = 40; i < b.length - 1; i++) {
            if (b[i] == (byte) 0xc0 && b[i + 1] == 0x2c) { b[i + 1] = 0x2b; return; }
            if (b[i] == 0x13 && b[i + 1] == 0x02) { b[i + 1] = 0x01; return; }
        }
    }

    /** 녹화한 바이트를 뜻도 모르는 채 새 연결로 그대로 보내요. 열쇠는 없어요. */
    static void again(byte[] tape) {
        try (var s = new Socket(WEB, 443)) {
            Thread.sleep(1000);
            s.setSoTimeout(500);
            s.getOutputStream().write(tape);
            try { s.getInputStream().readNBytes(65536); } catch (SocketTimeoutException quiet) { /* 더 안 옴 */ }
            System.out.println("녹화한 " + tape.length + "바이트를 한 번 더 보냄");
        } catch (Exception e) { System.out.println("다시 보내기 실패: " + e.getMessage()); }
    }
}
