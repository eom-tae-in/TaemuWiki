import java.net.URI;
import java.net.http.*;
import java.net.http.HttpResponse.BodyHandlers;

// 자바의 HttpClient가 리다이렉트를 어떻게 따라가는지 봐요
void main() throws Exception {
    String api = "http://api.example.com", shop = "http://shop.example.com/landed";
    var plain = HttpClient.newHttpClient();                       // 기본은 따라가지 않아요
    var follow = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();

    IO.println("기본 설정: " + plain.send(get(api + "/go/302"), BodyHandlers.ofString()).statusCode());
    for (int code : new int[] {301, 303, 308}) IO.print("POST " + code + ": " + follow.send(
            HttpRequest.newBuilder(URI.create(api + "/go/" + code)).POST(HttpRequest.BodyPublishers.ofString("x=1")).build(),
            BodyHandlers.ofString()).body());
    IO.print("같은 이름으로: " + follow.send(get(api + "/go/302"), BodyHandlers.ofString()).body());
    IO.print("다른 이름으로: " + follow.send(get(api + "/go/302?to=" + shop), BodyHandlers.ofString()).body());
    IO.println("끝없는 고리: " + follow.send(get(api + "/loop"), BodyHandlers.ofString()).statusCode());
}

HttpRequest get(String uri) {
    return HttpRequest.newBuilder(URI.create(uri)).header("Authorization", "Bearer practice").build();
}
