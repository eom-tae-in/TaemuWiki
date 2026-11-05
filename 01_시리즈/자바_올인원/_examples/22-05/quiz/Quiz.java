import java.net.URI;
import java.net.http.*;
import java.util.List;
import java.util.Map;

public class Quiz {
    public static void main(String[] args) {
        URI u = URI.create("https://shop.example.com/orders");
        HttpRequest get = HttpRequest.newBuilder(u).header("X-Id", "1").header("x-id", "2").build();
        System.out.println(get.method() + " " + get.headers().allValues("X-ID") + " " + get.timeout().isPresent() + " " + get.version().isPresent());

        HttpRequest post = HttpRequest.newBuilder(u).POST(HttpRequest.BodyPublishers.ofString("안녕")).build();
        System.out.println(post.method() + " " + post.bodyPublisher().orElseThrow().contentLength());

        try {
            HttpRequest.newBuilder(u).header("Host", "other.example.com");
            System.out.println("허용");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
        }

        HttpHeaders h = HttpHeaders.of(Map.of("Content-Type", List.of("text/plain")), (name, value) -> true);
        System.out.println(h.firstValue("content-type").orElse("-") + " " + h.map().keySet());
    }
}
