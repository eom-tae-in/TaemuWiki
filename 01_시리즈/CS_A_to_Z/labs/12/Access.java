import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** 익명, A 지역 회원, B 지역 담당자의 허용·거절 표를 실제 HTTP 응답으로 만들어요. */
public class Access {
    // region policy
    enum Action { VIEW_STATIONS, VIEW_BIKE, RENT, VIEW_APPROVALS, EDIT_POLICY }
    record User(String id, String region, Set<Action> allowed) {}

    static final Set<Action> PUBLIC = Set.of(Action.VIEW_STATIONS);
    static final Set<Action> MEMBER = Set.of(Action.VIEW_BIKE, Action.RENT);
    static final Set<Action> MANAGER = Set.of(Action.VIEW_BIKE, Action.VIEW_APPROVALS, Action.EDIT_POLICY);

    /** user는 서버의 세션에서 꺼낸 값이고, region은 주소에 적힌 값이에요. */
    static int decide(User user, Action action, String region) {
        if (PUBLIC.contains(action)) return 200;
        if (user == null) return 401;                          // 누구인지 몰라요
        if (!user.region().equals(region)) return 403;         // 누구인지는 알지만 이 지역은 안 돼요
        if (!user.allowed().contains(action)) return 403;      // 이 지역이지만 이 일은 안 돼요
        return action == Action.RENT ? 201 : 200;
    }
    // endregion

    /** 틀린 버전: 로그인했는지만 봐요. */
    static int onlyLogin(User user, Action action, String region) {
        if (PUBLIC.contains(action)) return 200;
        if (user == null) return 401;
        return action == Action.RENT ? 201 : 200;
    }

    interface Rule { int decide(User u, Action a, String region); }
    static final Map<String, User> SESSIONS = Map.of(
        "s-u1", new User("U1", "A", MEMBER), "s-mb", new User("MB", "B", MANAGER));

    static HttpServer serve(Rule rule) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/tenants/", ex -> {
            String[] p = ex.getRequestURI().getPath().split("/");     // ["", v1, tenants, A, 일]
            Action action = switch (ex.getRequestMethod() + " " + p[4]) {
                case "GET stations" -> Action.VIEW_STATIONS;
                case "GET bikes" -> Action.VIEW_BIKE;
                case "POST rental-approvals" -> Action.RENT;
                case "GET rental-approvals" -> Action.VIEW_APPROVALS;
                case "PUT policy" -> Action.EDIT_POLICY;
                default -> null;
            };
            String cookie = Objects.requireNonNullElse(ex.getRequestHeaders().getFirst("Cookie"), "");
            User user = SESSIONS.get(cookie.replace("session=", ""));
            int status = action == null ? 404 : rule.decide(user, action, p[3]);
            ex.getRequestBody().readAllBytes();
            ex.sendResponseHeaders(status, -1);
            ex.close();
        });
        server.start();
        return server;
    }

    static int call(int port, String session, String method, String path, String... header) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v1/tenants/" + path));
        if (session != null) b.header("Cookie", "session=" + session);
        if (header.length == 2) b.header(header[0], header[1]);
        b.method(method, HttpRequest.BodyPublishers.ofString(method.equals("GET") ? "" : "{\"bike_id\":\"B17\"}", StandardCharsets.UTF_8));
        try (HttpClient c = HttpClient.newHttpClient()) {
            return c.send(b.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        }
    }

    public static void main(String[] args) throws Exception {
        String[][] calls = {
            {"대여소 보기 (공개)", "GET", "stations"}, {"자전거 상태 보기", "GET", "bikes"},
            {"대여 승인", "POST", "rental-approvals"}, {"승인 기록 보기", "GET", "rental-approvals"}, {"정책 고치기", "PUT", "policy"}};
        HttpServer good = serve(Access::decide), bad = serve(Access::onlyLogin);
        int g = good.getAddress().getPort(), b = bad.getAddress().getPort(), holes = 0;
        System.out.println("지역 | 하려는 일            | 익명 | A 회원 U1 | B 담당자 MB");
        for (String region : List.of("A", "B")) for (String[] c : calls) {
            StringBuilder row = new StringBuilder(region + " | " + c[0] + " |");
            for (String s : new String[] {null, "s-u1", "s-mb"}) {
                int right = call(g, s, c[1], region + "/" + c[2]), wrong = call(b, s, c[1], region + "/" + c[2]);
                if (right != wrong) holes++;
                row.append(' ').append(right).append(right == wrong ? "" : " (로그인만 보면 " + wrong + ")").append(" |");
            }
            System.out.println(row);
        }
        System.out.println();
        System.out.println("로그인만 보는 서버에서 뚫린 칸: " + holes + "개");
        System.out.println("T5  U1이 B 지역 B17을 승인 요청: " + call(g, "s-u1", "POST", "B/rental-approvals"));
        System.out.println("T5' 헤더에 X-Region: A 를 붙여도:  " + call(g, "s-u1", "POST", "B/rental-approvals", "X-Region", "A"));
        good.stop(0); bad.stop(0);
    }
}
