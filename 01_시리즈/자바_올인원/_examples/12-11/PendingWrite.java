import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;

/** 쓰기가 끝나기 전에 또 write를 부르면 WritePendingException */
public class PendingWrite {
    public static void main(String[] args) throws Exception {
        try (var server = AsynchronousServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
             var client = AsynchronousSocketChannel.open()) {
            var accepted = server.accept();
            client.connect(server.getLocalAddress()).get();
            try (var peer = accepted.get()) {
                // 커널 버퍼가 빌 때는 큰 write도 "들어간 만큼"만 쓰고 바로 끝난다. 꽉 찰 때까지 채운다(상대는 읽지 않음)
                ByteBuffer big = ByteBuffer.allocate(50_000_000);
                var first = client.write(big);
                first.get();
                System.out.println("첫 write: 50,000,000바이트 중 일부만 씀? " + big.hasRemaining());
                java.util.concurrent.Future<Integer> pending;
                do { pending = client.write(big); Thread.sleep(50); } while (pending.isDone());

                try { client.write(ByteBuffer.allocate(1)); }
                catch (WritePendingException e) { System.out.println("끝나지 않은 write가 있을 때 또 write → " + e.getClass().getSimpleName()); }
            }
        }
    }
}
