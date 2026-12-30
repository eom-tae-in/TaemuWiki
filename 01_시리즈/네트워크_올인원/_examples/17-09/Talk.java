import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.*;

/** 같은 컴퓨터의 두 프로그램이 100바이트를 주고받아요. 주소만 다르고 코드는 같아요 */
class Talk {
    static final Path FILE = Path.of("/tmp/talk.sock");

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { echo(args[0]); return; }
        for (int round = 0; round < 3; round++) for (String kind : new String[]{"tcp", "unix"}) {
            Files.deleteIfExists(FILE);
            var other = new ProcessBuilder("java", "/ex/17-09/Talk.java", kind).inheritIO().start();      // 되돌려 주는 다른 프로세스
            try (var s = call(address(kind))) {
                ask(s, 20_000);                                                        // 몸 풀기
                long t = System.nanoTime(); ask(s, 100_000); t = System.nanoTime() - t;
                System.out.printf("%-4s  한 번 주고받기 %5.1fus%n", kind, t / 1e3 / 100_000);
            }
            other.waitFor();
        }
    }
    static SocketAddress address(String kind) { return kind.equals("unix") ? UnixDomainSocketAddress.of(FILE) : new InetSocketAddress("127.0.0.1", 8080); }

    static SocketChannel call(SocketAddress to) throws Exception {
        while (true) try { var s = SocketChannel.open(to); if (to instanceof InetSocketAddress) s.setOption(StandardSocketOptions.TCP_NODELAY, true); return s; } catch (java.io.IOException notYet) { Thread.sleep(50); }
    }
    static void ask(SocketChannel s, int times) throws Exception {
        var b = ByteBuffer.allocateDirect(100);
        for (int i = 0; i < times; i++) { b.clear(); while (b.hasRemaining()) s.write(b); b.clear(); while (b.hasRemaining()) s.read(b); }
    }
    static void echo(String kind) throws Exception {
        try (var door = ServerSocketChannel.open(kind.equals("unix") ? StandardProtocolFamily.UNIX : StandardProtocolFamily.INET).bind(address(kind)); var s = door.accept()) {
            if (kind.equals("tcp")) s.setOption(StandardSocketOptions.TCP_NODELAY, true);
            var b = ByteBuffer.allocateDirect(100);
            while (true) { b.clear(); while (b.hasRemaining()) if (s.read(b) < 0) return; b.flip(); while (b.hasRemaining()) s.write(b); }
        }
    }
}
