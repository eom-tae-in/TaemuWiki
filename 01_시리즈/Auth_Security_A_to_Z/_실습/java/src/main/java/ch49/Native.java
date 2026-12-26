package ch49;

import static kit.Kit.*;
import static ride.Ride.*;
import static ride.Trip.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import kit.Web;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.server.authorization.client.*;
import ride.*;

/** 컴퓨터에 설치하는 앱의 로그인. 브라우저를 열고, 내 컴퓨터의 빈 포트에서 답을 받아요. */
public class Native {
    @Import(Ride.class) @Configuration static class Lab {
        @Bean @Primary RegisteredClientRepository apps() { return new InMemoryRegisteredClientRepository(Issuer.mobile().redirectUris(u -> { u.clear(); u.add("http://127.0.0.1/callback"); }).build()); }
    }

    // #region app
    /** 로그인 한 번. 브라우저가 돌아올 문을 잠깐 열었다가 바로 닫아요. */
    static String signIn(Browser browser, String server) throws Exception {
        var back = new CompletableFuture<String>();
        var door = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        door.createContext("/callback", ex -> {
            back.complete(ex.getRequestURI().toString());
            byte[] bye = "앱으로 돌아가세요".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, bye.length);
            ex.getResponseBody().write(bye);
            ex.close();
        });
        door.start();
        try {
            int port = door.getAddress().getPort();               // 켤 때마다 달라요
            String here = "http://127.0.0.1:" + port + "/callback";
            var trip = new Trip(CLIENT, here, READ);
            browser.open(server + "/oauth2/authorize?" + Web.form(trip.ask));
            String came = back.get(5, TimeUnit.SECONDS);
            if (!trip.state.equals(Web.query(came, "state")))     // 내가 보낸 것인지
                throw new IllegalStateException("state");
            var form = trip.swap(Web.query(came, "code"));        // 검증 값을 함께
            return new Web.Caller(server).post("/oauth2/token", form).body();
        } finally {
            door.stop(0);
        }
    }
    // #endregion
    interface Browser { void open(String url); }

    /** 앱 파일에 적어 둔 비밀값. 이 값은 지어낸 것이에요. */
    static final class Shipped { static final String CLIENT_SECRET = "lab-secret-inside-the-app"; static String use() { return CLIENT_SECRET; } }

    public static void main(String[] args) throws Exception {
        int[] w = {46, 22};
        try (var s = Web.start(Lab.class, "spring.main.allow-bean-definition-overriding=true")) {
            var person = s.caller(); PortalDoor.login(person, "u1"); String[] ports = {"", ""};
            row(w, "루프백으로 로그인", "결과");
            for (int i = 0; i < 2; i++) { int k = i; String body = signIn(url -> { String to = person.get(url, "Accept", "text/html").header("Location"); ports[k] = to.replaceAll(".*:(\\d+)/.*", "$1"); new Web.Caller("").get(to); }, s.url("")); row(w, (i + 1) + "번째, 그때 빈 포트로", field(body, "access_token") != null ? "토큰을 받음" : body); }
            row(w, "두 번의 포트", ports[0].equals(ports[1]) ? "같음" : "다름");

            say(""); row(w, "다른 앱이 코드를 가로채면", "토큰 요청의 답");
            var trip = new Trip(CLIENT, "http://127.0.0.1:5000/callback", READ); String code = trip.go(person).query("code"); var form = new LinkedHashMap<>(trip.swap(code)); form.remove("code_verifier"); row(w, "검증 값 없이", s.caller().post("/oauth2/token", form, "Accept", "application/json").status());
            form.put("code_verifier", random()); row(w, "지어낸 검증 값으로", s.caller().post("/oauth2/token", form).status()); row(w, "진짜 앱이 자기 검증 값으로", s.caller().post("/oauth2/token", trip.swap(code)).status());

            say(""); row(w, "앱 파일에서 비밀값 찾기", "결과");
            // #region strings
            byte[] file = Shipped.class
                    .getResourceAsStream("Native$Shipped.class").readAllBytes();
            String text = new String(file, StandardCharsets.ISO_8859_1);
            boolean found = text.contains("lab-secret");      // 실행하지 않고 파일만 읽었어요
            // #endregion
            row(w, "배포한 .class 파일을 글자로 읽음", found ? "비밀값이 보임" : "안 보임");
        }
    }
}
