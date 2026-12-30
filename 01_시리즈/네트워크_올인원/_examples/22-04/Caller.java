import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.concurrent.Executors;

/** 대여 서비스. DNS 이름으로 자전거를 불러요.  java Caller.java bike.service.consul */
class Caller {
    static String call(String host) {
        try {                                              // 부를 때마다 새로 연결해요
            var c = (HttpURLConnection) URI.create("http://" + host + ":8080/bikes/7").toURL().openConnection();
            c.setRequestProperty("Connection", "close"); c.setConnectTimeout(1000); c.setReadTimeout(1000);
            return new String(c.getInputStream().readAllBytes(), "UTF-8");
        } catch (Exception e) { return "실패: " + e; }
    }
    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress(8080), 100);
        s.createContext("/rent", ex -> {
            byte[] b = call(a[0]).getBytes("UTF-8");
            ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
        });
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor()); s.start();
        System.out.println("대여 켜짐");
    }
}
