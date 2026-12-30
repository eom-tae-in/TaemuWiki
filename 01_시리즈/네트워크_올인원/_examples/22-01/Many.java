import java.net.URI;
import java.net.http.*;
import java.util.*;

/** 같은 주소를 차례로 여러 번 불러 걸린 시간을 재요.  java Many.java http://rental:8080/rent 2000 */
public class Many {
    public static void main(String[] a) throws Exception {
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(); var ask = HttpRequest.newBuilder(URI.create(a[0])).build(); int n = Integer.parseInt(a[1]);
        for (int i = 0; i < n; i++) http.send(ask, HttpResponse.BodyHandlers.ofString());                       // 몸풀기
        long[] took = new long[n];
        for (int i = 0; i < n; i++) { long t = System.nanoTime(); http.send(ask, HttpResponse.BodyHandlers.ofString()); took[i] = (System.nanoTime() - t) / 1000; }
        Arrays.sort(took); System.out.printf("가운데 %.2fms, 99%% %.2fms%n", took[n / 2] / 1000.0, took[n * 99 / 100] / 1000.0);
    }
}
