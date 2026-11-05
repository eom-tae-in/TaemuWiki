import java.net.*;
import java.nio.charset.StandardCharsets;

public class Quiz {
    public static void main(String[] args) {
        URI base = URI.create("https://shop.example.com/a/b/c.html");
        System.out.println(base.resolve("../d/e.html") + " " + base.resolve("?x=1").getPath());

        System.out.println(URI.create("/a/./b/../../c").normalize() + " [" + URI.create("https://shop.example.com/x%20y").getPath() + "]");

        String q = URLEncoder.encode("1+1=2 & 3", StandardCharsets.UTF_8);
        System.out.println(q + " " + URLDecoder.decode(q, StandardCharsets.UTF_8) + " " + URI.create("/p/" + q).getPath());
    }
}
