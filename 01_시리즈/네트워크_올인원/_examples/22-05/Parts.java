import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** 뒤쪽 서비스.  java Parts.java bike|pay|point   (자전거, 요금, 후기) */
class Parts {
    static volatile int slow = 0;                             // /slow/500 으로 후기를 느리게 해요
    static String bike(String id) {
        return "{\"id\":" + id + ",\"name\":\"한강 " + id + "호\",\"lat\":37.52,\"lng\":126.93,\"battery\":81,"
             + "\"photo\":\"https://img.example.com/bikes/" + id + ".jpg\",\"spec\":\"" + "가".repeat(400) + "\"}";
    }
    static String reviews() {
        var b = new StringBuilder("[");
        for (int i = 1; i <= 30; i++) b.append(i > 1 ? "," : "").append("{\"who\":\"손님").append(i).append("\",\"text\":\"").append("좋아요 ".repeat(15)).append("\"}");
        return b + "]";
    }
    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress(8080), 1000);
        s.createContext("/", ex -> {
            String p = ex.getRequestURI().getPath(), id = p.substring(p.lastIndexOf('/') + 1);
            if (p.startsWith("/slow/")) slow = Integer.parseInt(id);
            else try { Thread.sleep(5 + slow); } catch (InterruptedException e) { }
            byte[] b = (switch (a[0]) { case "bike" -> bike(id); case "pay" -> "{\"perMinute\":150,\"unlock\":1000}"; default -> reviews(); }).getBytes("UTF-8");
            ex.getResponseHeaders().set("Content-Type", "application/json"); ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
        });
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor()); s.start(); System.out.println(a[0] + " 켜짐");
    }
}
