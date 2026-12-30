import java.net.*;
import java.nio.*;
import java.nio.channels.*;
import java.util.*;
import java.util.concurrent.*;

/** 답이 100, 200, 300ms 걸리는 곳 셋에 묻는 네 가지 방법. 걸린 시간, read를 부른 횟수, 쓴 CPU를 견줘요 */
class Ways {
    static final int[] SLOW = {100, 200, 300};
    static final InetSocketAddress SHOP = new InetSocketAddress("127.0.0.1", 8080);
    static long asks;                                                  // read를 부른 횟수

    interface Way { void run() throws Exception; }
    static void time(String name, Way way) throws Exception {
        asks = 0; long cpu = ProcessHandle.current().info().totalCpuDuration().get().toMillis(), t = System.nanoTime(); way.run();
        System.out.printf("%-22s %4dms   read %,9d번   CPU %3dms%n", name, (System.nanoTime() - t) / 1_000_000, asks,
            ProcessHandle.current().info().totalCpuDuration().get().toMillis() - cpu);
    }
    static SocketChannel ask(int ms) throws Exception { var c = SocketChannel.open(SHOP); c.write(ByteBuffer.wrap(new byte[]{(byte) (ms / 100)})); return c; }
    static synchronized void count() { asks++; }

    static void serve(SocketChannel g) {
        Thread.startVirtualThread(() -> { try (g) { var b = ByteBuffer.allocate(1); g.read(b); Thread.sleep(b.get(0) * 100L); g.write(ByteBuffer.wrap("ok".getBytes())); } catch (Exception e) { } });
    }

    static void oneByOne() throws Exception {                          // 하나씩, 답이 올 때까지 자요
        for (int ms : SLOW) try (var c = ask(ms)) { count(); c.read(ByteBuffer.allocate(10)); }
    }
    static void threads() throws Exception {                           // 스레드 셋이 하나씩 맡아서 자요
        var all = new ArrayList<Thread>();
        for (int ms : SLOW) all.add(Thread.ofPlatform().start(() -> { try (var c = ask(ms)) { count(); c.read(ByteBuffer.allocate(10)); } catch (Exception e) { } }));
        for (var t : all) t.join();
    }
    static void keepAsking() throws Exception {                        // 안 자고 계속 물어봐요
        var left = new ArrayList<SocketChannel>();
        for (int ms : SLOW) { var c = ask(ms); c.configureBlocking(false); left.add(c); }
        while (!left.isEmpty()) left.removeIf(c -> { try { count(); return c.read(ByteBuffer.allocate(10)) > 0; } catch (Exception e) { return true; } });
    }
    static void tellMe() throws Exception {                            // 맡겨 두고, 끝나면 이 함수를 불러 달라고 해요
        var done = new CountDownLatch(SLOW.length);
        for (int ms : SLOW) {
            var c = AsynchronousSocketChannel.open(); c.connect(SHOP).get(); c.write(ByteBuffer.wrap(new byte[]{(byte) (ms / 100)})).get(); count();
            c.read(ByteBuffer.allocate(10), null, new CompletionHandler<Integer, Void>() {
                public void completed(Integer n, Void x) { done.countDown(); }
                public void failed(Throwable e, Void x) { done.countDown(); }
            });
        }
        done.await();
    }
    public static void main(String[] args) throws Exception {
        var door = ServerSocketChannel.open().bind(SHOP);              // 받은 숫자 × 100ms 뒤에 답하는 가게
        Thread.startVirtualThread(() -> { try { while (true) serve(door.accept()); } catch (Exception e) { } });
        oneByOne(); threads(); keepAsking(); tellMe();                 // 자바가 몸을 푸는 첫 번째는 안 세요
        time("하나씩 기다리기", Ways::oneByOne); time("스레드 셋이 기다리기", Ways::threads);
        time("안 자고 계속 묻기", Ways::keepAsking); time("끝나면 알려 달라기", Ways::tellMe);
        System.exit(0);
    }
}
