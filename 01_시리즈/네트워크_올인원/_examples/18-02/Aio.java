import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;

/** 다 읽으면 불러 달라고 맡기는 방식(NIO.2) */
class Aio {
    public static void main(String[] args) throws Exception {
        try (var door = AsynchronousServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0)); var mina = AsynchronousSocketChannel.open()) {
            var coming = door.accept(); mina.connect(door.getLocalAddress()).get(); var shop = coming.get(); var buf = ByteBuffer.allocate(100);
            shop.read(buf, null, new CompletionHandler<Integer, Object>() {
                public void completed(Integer n, Object a) { System.out.println("다 읽었어요: " + n + "바이트, 부른 스레드 " + Thread.currentThread().getName()); }
                public void failed(Throwable e, Object a) { System.out.println(e); }
            });
            System.out.println("맡기고 바로 다음 줄이에요, 스레드 " + Thread.currentThread().getName());
            Thread.sleep(100); mina.write(ByteBuffer.wrap("hello".getBytes())).get(); Thread.sleep(100);
        }
    }
}
