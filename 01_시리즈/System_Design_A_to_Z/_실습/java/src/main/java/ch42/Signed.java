package ch42;

import static lab.Lab.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

/** 올리기 주소 하나로 무엇까지 할 수 있는지 하나씩 어겨 봐요. 저장소는 서명을 진짜로 확인해요. */
public class Signed {
    static HttpClient http() { return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(); }        // 거절한 연결은 저장소가 닫아서 매번 새로 열어요
    static int put(String url, String type, byte[] body) throws Exception {
        var ask = HttpRequest.newBuilder(URI.create(url)).header("Content-Type", type).header("If-None-Match", "*").PUT(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        for (int i = 1; ; i++) {
            try { return http().send(ask, HttpResponse.BodyHandlers.ofString()).statusCode(); }
            catch (java.io.IOException cut) { if (i == 5) throw cut; }       // 저장소가 본문을 다 받기 전에 거절하고 끊으면, 백 번에 두세 번은 답(403) 대신 끊김만 보여요
        }
    }
    static int get(String url) throws Exception { return http().send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.discarding()).statusCode(); }
    public static void main(String[] a) throws Exception {
        Store.fresh(); byte[] photo = new byte[50_000], big = new byte[500_000];
        String key = "report/F1/P1"; var ticket = Store.uploadUrl(key, "image/jpeg", photo.length, Duration.ofMinutes(5)); String url = ticket.url().toString();
        say("서명에 들어간 것: %s", String.join(", ", ticket.signedHeaders().keySet().stream().sorted().toList()));
        say("[어기는 것]                            [저장소의 답]");
        say("%s%d", pad("크기를 열 배로", 40), put(url, "image/jpeg", big));
        say("%s%d", pad("형식을 text/html로", 40), put(url, "text/html", photo));
        say("%s%d", pad("이름을 남의 사진 P2로", 40), put(url.replace("/P1?", "/P2?"), "image/jpeg", photo));
        say("%s%d", pad("이 주소로 읽기", 40), get(url));
        say("%s%d", pad("약속대로 올리기", 40), put(url, "image/jpeg", photo));
        say("%s%d", pad("같은 주소로 한 번 더(덮어쓰기)", 40), put(url, "image/jpeg", photo));
        var html = "<script>alert(1)</script>".getBytes(); var t3 = Store.uploadUrl("report/F1/P3", "image/jpeg", html.length, Duration.ofMinutes(5));
        say("%s%d", pad("속은 HTML, 형식은 image/jpeg", 40), put(t3.url().toString(), "image/jpeg", html));
        var late = Store.uploadUrl("report/F1/P4", "image/jpeg", photo.length, Duration.ofSeconds(1)); Thread.sleep(2500);
        say("%s%d", pad("1초짜리 주소를 2.5초 뒤에", 40), put(late.url().toString(), "image/jpeg", photo));
        say(""); say("[보기 주소]"); String view = Store.viewUrl(key, Duration.ofSeconds(2)).url().toString();
        say("%s%d", pad("주소 없이 사진 이름만으로", 40), get(s3Url() + "/photos/" + key));
        say("%s%d", pad("받은 사람이 친구에게 넘긴 주소", 40), get(view)); Thread.sleep(3500);
        say("%s%d", pad("2초짜리 주소를 3.5초 뒤에", 40), get(view));
    }
}
