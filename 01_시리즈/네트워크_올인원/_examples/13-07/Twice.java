import java.net.URI;
import java.net.http.*;
import javax.net.ssl.*;

/** 새 연결을 세 번 만들어요. 열쇠고리(SSLContext)를 함께 쓸 때와 매번 새로 만들 때 서버가 재개로 보는지 견줘요. */
public class Twice {
    public static void main(String[] a) throws Exception {
        var shared = SSLContext.getDefault();
        for (int i = 0; i < 3; i++) call("shared", shared);
        for (int i = 0; i < 3; i++) call("fresh", fresh());
    }

    /** 요청마다 HttpClient를 새로 만드니 TCP와 TLS도 매번 새로 연결해요. */
    static void call(String who, SSLContext context) throws Exception {
        try (var http = HttpClient.newBuilder().sslContext(context).build()) {
            var req = HttpRequest.newBuilder(URI.create("https://api.example.com/price")).header("X-Who", who).build();
            http.send(req, HttpResponse.BodyHandlers.ofString());
        }
    }

    static SSLContext fresh() throws Exception {
        var c = SSLContext.getInstance("TLS");
        c.init(null, null, null);
        return c;
    }
}
