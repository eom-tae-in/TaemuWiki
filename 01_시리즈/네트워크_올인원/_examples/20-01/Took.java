import java.net.URI;
import java.net.http.*;
import java.util.Arrays;

/** 주소들을 번갈아 불러 걸린 시간의 가운데값과 99%를 재요.  java Took.java 횟수 "이름=주소"… */
class Took {
    public static void main(String[] a) throws Exception {
        int n = Integer.parseInt(a[0]), m = a.length - 1;
        long[][] took = new long[m][n]; int[] code = new int[m];
        try (var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
            for (int k = -1000; k < n; k++) {                      // 앞의 1,000번은 몸풀기라 버려요
                for (int i = 0; i < m; i++) {
                    var ask = HttpRequest.newBuilder(URI.create(a[i + 1].split("=", 2)[1]))
                            .header("Authorization", "Bearer mina-7f3a").build();
                    long s = System.nanoTime();
                    code[i] = http.send(ask, HttpResponse.BodyHandlers.ofString()).statusCode();
                    if (k >= 0) took[i][k] = System.nanoTime() - s;
                }
            }
        }
        for (int i = 0; i < m; i++) {
            Arrays.sort(took[i]);
            System.out.printf("%-12s %d  가운데값 %.2fms  99%% %.2fms%n", a[i + 1].split("=")[0], code[i],
                    took[i][n / 2] / 1e6, took[i][n * 99 / 100] / 1e6);
        }
    }
}
