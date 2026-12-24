package cafe.support;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 쿠키를 기억하고 리다이렉트를 따라가는 손님의 브라우저. 하나가 손님 한 명이에요. */
public class Browser {
    private final CookieManager cookies = new CookieManager();
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies)
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final String cafe;

    public Browser(int port) {
        cafe = "http://localhost:" + port;
    }

    /** 로그인하고 마지막에 도착한 주소를 돌려줘요. */
    public String login(String loginId, String password) {
        String form = "username=" + loginId + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8)
                + "&_csrf=" + hiddenCsrf(send(get("/login")).body());
        return send(HttpRequest.newBuilder(URI.create(cafe + "/login")).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))).uri().getPath();
    }

    public String loginWithKakao() {
        return send(get("/oauth2/authorization/kakao")).uri().getPath();
    }

    public HttpResponse<String> token() {
        send(get("/"));                                                   // 화면을 열면 CSRF 쿠키가 와요
        return send(HttpRequest.newBuilder(URI.create(cafe + "/auth/token")).header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"))
                .POST(HttpRequest.BodyPublishers.noBody()));
    }

    public HttpResponse<String> tokenWithoutCsrf() {
        return send(HttpRequest.newBuilder(URI.create(cafe + "/auth/token")).POST(HttpRequest.BodyPublishers.noBody()));
    }

    public String cookie(String name) {
        return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals(name))
                .map(HttpCookie::getValue).findFirst().orElse("");
    }

    private HttpRequest.Builder get(String path) {
        return HttpRequest.newBuilder(URI.create(cafe + path)).header("Accept", "text/html");
    }

    private HttpResponse<String> send(HttpRequest.Builder request) {
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hiddenCsrf(String html) {
        Matcher matcher = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"").matcher(html);
        if (!matcher.find()) {
            throw new IllegalStateException("로그인 화면에 CSRF 칸이 없어요");
        }
        return matcher.group(1);
    }
}
