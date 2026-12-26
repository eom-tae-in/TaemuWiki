package cards;

import static kit.Kit.*;

import java.util.Map;
import kit.Web;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ride.Mint;
import ride.PortalDoor;
import ride.Ride;

/** D01~D05: 세션과 CSRF와 CORS를 한 항목씩 바꿔 봐요. 세션 번호는 찍지 않고 달라졌는지만 봐요. */
public class Portal {
    static final int[] W = {46, 8};
    static void line(Object... cells) { row(W, cells); }
    public static void main(String[] args) {
        try (var s = Web.start(Ride.class)) {
            var c = s.caller();
            switch (args[0]) {
                case "D01" -> { line("한 일", "결과"); PortalDoor.csrf(c); String before = c.cookies.get("JSESSIONID"); line("로그인 전 /portal", c.get("/portal").status()); PortalDoor.login(c, "u1"); line("세션 번호", before.equals(c.cookies.get("JSESSIONID")) ? "그대로" : "바뀜"); line("로그인 뒤 /portal", c.get("/portal").status()); }
                case "D02" -> { line("한 일", "답"); PortalDoor.login(c, "u1"); line("세션으로 /portal", c.get("/portal").status()); line("같은 세션으로 /api/…/R1", c.get("/api/tenants/A/rentals/R1").status()); line("액세스 토큰으로 /api/…/R1", s.caller().with(Mint.access(s.get(JwtEncoder.class), "u1", Ride.READ)).get("/api/tenants/A/rentals/R1").status()); }
                case "D03" -> { line("같은 세션으로 POST /portal/notice", "답"); PortalDoor.login(c, "u1"); line("CSRF 값 없이", c.post("/portal/notice").status()); line("틀린 CSRF 값", c.post("/portal/notice", Map.of("_csrf", "x")).status()); line("맞는 CSRF 값", c.post("/portal/notice", Map.of("_csrf", PortalDoor.csrf(c))).status()); }
                case "D04" -> { line("한 일", "답"); PortalDoor.login(c, "u1"); var kept = s.caller(); kept.cookies.putAll(c.cookies); line("CSRF 값 없이 POST /logout", c.post("/logout").status()); line("그 뒤 /portal", c.get("/portal").status()); line("맞는 값으로 POST /logout", c.post("/logout", Map.of("_csrf", PortalDoor.csrf(c))).status()); line("적어 둔 옛 세션으로 /portal", kept.get("/portal").status()); }
                case "D05" -> { int[] w = {40, 8}; row(w, "요청", "답", "Access-Control-Allow-Origin"); String p = "/api/tenants/A/rentals/R1";
                    for (String[] r : new String[][]{{"OPTIONS", Ride.WEB, "web이 미리 묻기"}, {"OPTIONS", "https://evil.other.test", "evil이 미리 묻기"}, {"GET", Ride.WEB, "web이 토큰 없이 GET"}, {"GET", "https://evil.other.test", "evil이 토큰 없이 GET"}}) {
                        var a = r[0].equals("OPTIONS") ? c.send("OPTIONS", p, null, "Origin", r[1], "Access-Control-Request-Method", "GET", "Access-Control-Request-Headers", "authorization") : c.get(p, "Origin", r[1]); String allow = a.header("Access-Control-Allow-Origin"); row(w, r[2], a.status(), allow.isEmpty() ? "없음" : allow); }
                    String token = Mint.access(s.get(JwtEncoder.class), "u1", Ride.READ); row(w, "프로그램이 Origin 없이 토큰으로 GET", s.caller().with(token).get(p).status(), "없음");
                }
                default -> throw new IllegalArgumentException(args[0]);
            }
        }
    }
}
