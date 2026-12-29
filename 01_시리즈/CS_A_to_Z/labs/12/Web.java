import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 사이트 두 개를 내 컴퓨터에 띄워요. localhost:8081은 대여 사이트, 127.0.0.1:8082는 남의 사이트예요. */
public class Web {
    // region encode
    static String html(String s) {                       // HTML 글자 자리에 넣을 때의 인코딩
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
    // endregion

    // region csrf
    static boolean sameSite(Headers h) {
        String site = h.getFirst("Sec-Fetch-Site");      // 브라우저가 붙이고, 페이지의 스크립트는 못 바꿔요
        if (site != null) return site.equals("same-origin");
        return "http://localhost:8081".equals(h.getFirst("Origin"));   // 이 헤더가 없는 옛 브라우저
    }
    // endregion

    static void send(HttpExchange ex, int status, String body, String... headers) throws java.io.IOException {
        byte[] b = ("<!doctype html><meta charset=utf-8>" + body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
        for (int i = 0; i < headers.length; i += 2) ex.getResponseHeaders().add(headers[i], headers[i + 1]);
        ex.sendResponseHeaders(status, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }

    public static void main(String[] args) throws Exception {
        HttpServer rental = HttpServer.create(new InetSocketAddress("127.0.0.1", 8081), 0);
        rental.createContext("/login", ex -> send(ex, 200, "로그인함",
            "Set-Cookie", "strict=1; Path=/; HttpOnly; Max-Age=3600; SameSite=Strict",
            "Set-Cookie", "lax=1; Path=/; HttpOnly; Max-Age=3600; SameSite=Lax",
            "Set-Cookie", "none=1; Path=/; HttpOnly; Max-Age=3600; SameSite=None; Secure"));
        rental.createContext("/return", ex -> {
            Headers h = ex.getRequestHeaders();
            ex.getRequestBody().readAllBytes();
            System.out.println(ex.getRequestMethod() + " /return  쿠키: " + h.getFirst("Cookie") + "  Sec-Fetch-Site: " + h.getFirst("Sec-Fetch-Site")
                + "  Origin: " + Objects.requireNonNullElse(h.getFirst("Origin"), "없음") + "  → " + (sameSite(h) ? "처리" : "403 거절"));
            send(ex, sameSite(h) ? 200 : 403, "끝");
        });
        rental.createContext("/mypage", ex -> send(ex, 200, "<form id=f method=post action=/return></form><script>document.forms[0].submit()</script>"));
        String memo = "<img src=x onerror=\"document.title='스크립트가 실행됨'\">";     // 회원이 메모에 적은 글
        rental.createContext("/memo", ex -> {
            String q = Objects.requireNonNullElse(ex.getRequestURI().getQuery(), "");
            String shown = q.contains("safe") ? html(memo) : memo;
            String[] csp = q.contains("csp") ? new String[] {"Content-Security-Policy", "default-src 'self'"} : new String[0];
            send(ex, 200, "<title>메모</title><p>" + shown + "</p>", csp);
        });
        HttpServer other = HttpServer.create(new InetSocketAddress("127.0.0.1", 8082), 0);
        other.createContext("/post", ex -> send(ex, 200,
            "<form method=post action=http://localhost:8081/return></form><script>document.forms[0].submit()</script>"));
        other.createContext("/link", ex -> send(ex, 200, "<script>location='http://localhost:8081/return'</script>"));
        rental.start(); other.start();
        System.out.println("준비됨");
    }
}
