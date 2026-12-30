import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** 자전거 서비스 한 대.  java Bike.java 1호기 */
class Bike {
    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress(8080), 100);
        s.createContext("/", ex -> {                       // /health로 물어도 200이에요
            byte[] b = (a[0] + "가 답함").getBytes("UTF-8");
            ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
        });
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor()); s.start();
        System.out.println(a[0] + " 켜짐");
    }
}
