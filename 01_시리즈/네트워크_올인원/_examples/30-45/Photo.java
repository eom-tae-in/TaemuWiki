import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** 사진을 줄여 주는 서버. 사진 한 장을 1초 동안 메모리에 쥐고 일해요. 메모리가 모자라면 자바가 스스로 꺼져요(-XX:+ExitOnOutOfMemoryError) */
class Photo {
    static final AtomicInteger busy = new AtomicInteger();

    public static void main(String[] a) throws Exception {
        Thread.sleep(4000 + (long) (Math.random() * 6000));     // 켜질 때 준비하는 시간. 4초에서 10초
        var s = HttpServer.create(new InetSocketAddress(8080), 1024);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/health", x -> { x.sendResponseHeaders(200, -1); x.close(); });
        s.createContext("/photo", x -> {
            busy.incrementAndGet();
            try {
                byte[] photo = new byte[3_000_000];             // 사진 한 장
                Arrays.fill(photo, (byte) 1);
                Thread.sleep(1000);                             // 줄이는 일
                x.sendResponseHeaders(200, 2); x.getResponseBody().write(photo, 0, 2);
            } catch (InterruptedException e) { throw new RuntimeException(e); }
            finally { busy.decrementAndGet(); x.close(); }
        });
        s.start();
        System.out.println("켜짐");
    }
}
