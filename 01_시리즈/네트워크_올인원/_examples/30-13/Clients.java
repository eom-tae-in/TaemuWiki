import java.io.File;
import java.net.URI;
import java.net.http.*;
import java.util.*;

/** HttpClient를 요청마다 새로 만들면 파일 번호와 스레드가 얼마나 드나. java Clients.java 주소 [new|one] */
class Clients {
    static void show(String when) { System.out.println(when + ": 파일 번호 " + new File("/proc/self/fd").list().length + ", 스레드 " + Thread.getAllStackTraces().size()); }
    public static void main(String[] a) throws Exception {
        var keep = new ArrayList<HttpClient>(); var one = HttpClient.newHttpClient(); show("처음");
        for (int i = 0; i < 100; i++) {
            var c = a[1].equals("new") ? HttpClient.newHttpClient() : one; keep.add(c);
            c.send(HttpRequest.newBuilder(URI.create(a[0])).build(), HttpResponse.BodyHandlers.ofString());
        }
        show("100번 부른 뒤");
    }
}
