import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** 주문이 끝나면 부르는 알림 서버예요. 한 건에 100ms가 걸려요. */
public class Slow {
    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress(8080), 100);
        s.createContext("/work", x -> { try { Thread.sleep(100); } catch (InterruptedException e) { } x.sendResponseHeaders(200, -1); x.close(); });
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor()); s.start(); System.out.println("켜짐");
    }
}
