import java.net.URI;
import java.net.http.*;
import java.nio.file.*;

// 사용: java Resume.java 주소 파일 [끊을 곳]   끊긴 파일을 이어받아요. 파일이 바뀌었으면 처음부터 받아요
void main(String[] a) throws Exception {
    Path file = Path.of(a[1]), tag = Path.of(a[1] + ".etag");
    long have = Files.exists(file) && Files.exists(tag) ? Files.size(file) : 0;

    var q = HttpRequest.newBuilder(URI.create(a[0]));
    if (have > 0) q.header("Range", "bytes=" + have + "-").header("If-Range", Files.readString(tag));
    var r = HttpClient.newHttpClient().send(q.build(), HttpResponse.BodyHandlers.ofInputStream());

    boolean rest = r.statusCode() == 206;                         // 200이면 처음부터 다시예요
    r.headers().firstValue("etag").ifPresent(t -> { try { Files.writeString(tag, t); } catch (Exception e) { } });
    long stop = a.length > 2 ? Long.parseLong(a[2]) : Long.MAX_VALUE;   // 일부러 끊어 보는 자리
    try (var in = r.body(); var out = rest ? Files.newOutputStream(file, StandardOpenOption.APPEND) : Files.newOutputStream(file)) {
        byte[] b = new byte[8192];
        for (int n; stop > 0 && (n = in.read(b, 0, (int) Math.min(b.length, stop))) > 0; stop -= n) out.write(b, 0, n);
    }
    IO.println(r.statusCode() + " 이미 " + have + ", 지금 " + Files.size(file) + "바이트");
}
