import java.net.URI;
import java.net.http.*;

/** 자바는 HTTP_PROXY 환경 변수를 볼까요?  java Who.java http://주소 */
class Who {
    public static void main(String[] a) throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            var ask = HttpRequest.newBuilder(URI.create(a[0])).version(HttpClient.Version.HTTP_1_1).build();
            System.out.print(http.send(ask, HttpResponse.BodyHandlers.ofString()).body());
        }
    }
}
