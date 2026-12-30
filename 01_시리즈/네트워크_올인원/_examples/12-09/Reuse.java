import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;

// 자바의 HttpClient가 연결을 다시 쓰는지 봐요
void main() throws Exception {
    URI hi = URI.create("http://172.28.64.17:8080/hi");
    for (int i = 0; i < 3; i++) IO.print("매번 새 클라이언트: " + HttpClient.newHttpClient().send(
            HttpRequest.newBuilder(hi).build(), BodyHandlers.ofString()).body());

    var client = HttpClient.newHttpClient();
    for (int i = 0; i < 3; i++) IO.print("하나로 계속: " + client.send(
            HttpRequest.newBuilder(hi).build(), BodyHandlers.ofString()).body());

    var closing = HttpRequest.newBuilder(URI.create("http://172.28.64.17:8080/closing"));
    IO.print("닫는 순간의 GET: " + client.send(closing.build(), BodyHandlers.ofString()).body());
    try {
        client.send(closing.POST(BodyPublishers.ofString("x=1")).build(), BodyHandlers.ofString());
    } catch (IOException e) { IO.println("닫는 순간의 POST: " + e.getMessage()); }
}
