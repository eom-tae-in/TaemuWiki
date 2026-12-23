package cafe.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** 카카오인 척하는 서버. 카카오 문서에 적힌 세 주소를 같은 규칙으로 흉내 내요. */
public class FakeKakao implements AutoCloseable {
    private final HttpServer server;
    private final Map<String, String> codes = new ConcurrentHashMap<>();       // 인가 코드 → 별명까지 담은 회원 정보
    private volatile String nextUser = user(1001, "라이언");

    public FakeKakao() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/oauth/authorize", this::authorize);
        server.createContext("/oauth/token", this::token);
        server.createContext("/v2/user/me", this::me);
        server.start();
    }

    public String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public void nextUser(long id, String nickname) {
        nextUser = user(id, nickname);
    }

    private static String user(long id, String nickname) {
        String profile = nickname == null ? "{}" : "{\"nickname\":\"" + nickname + "\"}";      // 동의하지 않으면 칸이 없어요
        return "{\"id\":" + id + ",\"kakao_account\":{\"profile\":" + profile + "}}";
    }

    /** 손님이 "동의하고 계속하기"를 눌렀다 치고 바로 돌려보내요. */
    private void authorize(HttpExchange exchange) throws IOException {
        Map<String, String> query = form(exchange.getRequestURI().getRawQuery());
        String code = UUID.randomUUID().toString();
        codes.put(code, nextUser);
        URI back = URI.create(query.get("redirect_uri") + "?code=" + code + "&state=" + exchange.getRequestURI().getRawQuery()
                .replaceAll("(^|.*&)state=([^&]*).*", "$2"));
        exchange.getResponseHeaders().add("Location", back.toString());
        exchange.sendResponseHeaders(302, -1);
        exchange.close();
    }

    private void token(HttpExchange exchange) throws IOException {
        Map<String, String> body = form(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        boolean ok = "test-key".equals(body.get("client_id")) && "test-secret".equals(body.get("client_secret"))
                && codes.containsKey(body.get("code"));
        reply(exchange, ok ? 200 : 401, ok
                ? "{\"token_type\":\"bearer\",\"access_token\":\"" + body.get("code") + "\",\"expires_in\":21599}"
                : "{\"error\":\"invalid_client\"}");
    }

    private void me(HttpExchange exchange) throws IOException {
        String token = exchange.getRequestHeaders().getFirst("Authorization").substring("Bearer ".length());
        String user = codes.remove(token);
        reply(exchange, user == null ? 401 : 200, user == null ? "{\"code\":-401}" : user);
    }

    private static void reply(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (exchange) {
            exchange.getResponseBody().write(bytes);
        }
    }

    private static Map<String, String> form(String encoded) {
        return Arrays.stream(encoded.split("&")).map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(p -> p[0], p -> URLDecoder.decode(p[1], StandardCharsets.UTF_8)));
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
