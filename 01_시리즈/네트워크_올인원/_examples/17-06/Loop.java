import java.net.*;
import java.nio.*;
import java.nio.channels.*;
import java.util.*;

/** 스레드 하나로 모두를 받는 서버. 받은 글을 돌려주고, "slow"가 오면 일부러 1초를 자요 */
class Loop {
    static void serve() throws Exception {
        var desk = Selector.open();                                    // 준비된 연결을 알려 주는 창구(리눅스에서는 epoll)
        var door = ServerSocketChannel.open().bind(new InetSocketAddress(8080), 4096); door.configureBlocking(false);
        door.register(desk, SelectionKey.OP_ACCEPT);
        var b = ByteBuffer.allocate(1024);
        while (true) {
            desk.select(key -> {                                       // 준비된 것이 생길 때까지 자다가, 그것들만 돌아요
                try {
                    if (key.isAcceptable()) { var g = door.accept(); if (g != null) { g.configureBlocking(false); g.register(desk, SelectionKey.OP_READ); } return; }
                    var guest = (SocketChannel) key.channel(); b.clear();
                    if (guest.read(b) < 0) { guest.close(); return; }
                    if (new String(b.array(), 0, b.position()).startsWith("slow")) Thread.sleep(1000);   // 하면 안 되는 일
                    guest.write(b.flip());
                } catch (Exception e) { key.cancel(); }
            });
        }
    }
    static long ask(Socket s, String word) throws Exception {
        long t = System.nanoTime(); s.getOutputStream().write(word.getBytes()); s.getInputStream().readNBytes(word.length()); return (System.nanoTime() - t) / 1000;
    }
    public static void main(String[] args) throws Exception {
        Thread.ofPlatform().daemon().name("desk").start(() -> { try { serve(); } catch (Exception e) { e.printStackTrace(); } }); Thread.sleep(300);
        var idle = new ArrayList<Socket>(); for (int i = 0; i < 5000; i++) idle.add(new Socket("127.0.0.1", 8080));
        var mina = new Socket("127.0.0.1", 8080); var jun = new Socket("127.0.0.1", 8080);
        for (int i = 0; i < 2000; i++) ask(mina, "hi");
        var took = new long[100]; for (int i = 0; i < 100; i++) took[i] = ask(mina, "hi"); Arrays.sort(took);
        System.out.println("조용한 연결 5,000개, 서버 스레드 하나, mina의 답 " + took[50] + "us");
        Thread.startVirtualThread(() -> { try { ask(jun, "slow"); } catch (Exception e) { } }); Thread.sleep(50);
        System.out.println("jun의 일이 1초 자는 동안, mina의 답 " + ask(mina, "hi") / 1000 + "ms");
        System.exit(0);
    }
}
