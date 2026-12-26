package ch01;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.List;
import java.util.Map;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ride.Keys;
import ride.Mint;
import ride.PortalDoor;
import ride.Ride;

/** 같은 서버에 찾아온 다섯 손님. 서버가 만든 "나"가 어떻게 다른지 봐요. */
public class FiveSubjects {
    // #region who
    /** 누가(사람), 무엇으로(앱), 어디서(기계) 왔는지. 모르는 칸은 비워 둬요. */
    record Who(String kind, String person, String app, String machine) {
        static final Who NOBODY = new Who("익명", "", "", "");

        static Who of(Authentication auth) {
            if (auth instanceof AnonymousAuthenticationToken) return NOBODY;
            if (!(auth instanceof JwtAuthenticationToken token))
                return new Who("사람", auth.getName(), "브라우저 포털", "");
            Jwt jwt = token.getToken();
            String app = jwt.getClaimAsString("client_id");
            String sub = jwt.getSubject();
            if (sub.startsWith("lock-")) return new Who("장치", "", app, sub);
            if (sub.equals(app)) return new Who("서비스", "", app, "");   // 사람 없이 온 프로그램
            return new Who("사람", sub, app, "");
        }
    }
    // #endregion

    @Boot @Import({Keys.class, PortalDoor.class, Desk.class})
    static class App {
        @Bean @Order(1) SecurityFilterChain desk(HttpSecurity http, JwtDecoder any) throws Exception {
            return http.securityMatcher("/api/who").authorizeHttpRequests(a -> a.anyRequest().permitAll())
                    .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
        @Bean @Order(2) SecurityFilterChain home(HttpSecurity http) throws Exception {
            return http.securityMatcher("/portal/who").authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
        }
        /** 이 장에서는 앱 네 가지를 모두 받아요. 진짜 API의 검증은 37장에서 해요. */
        @Bean @org.springframework.context.annotation.Primary JwtDecoder any(com.nimbusds.jose.jwk.RSAKey key) throws Exception {
            var d = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).validateType(false).build();
            d.setJwtValidator(new JwtIssuerValidator(ISSUER)); return d;
        }
    }

    @RestController
    static class Desk {
        @GetMapping({"/api/who", "/portal/who"}) Map<String, String> who() {
            var auth = SecurityContextHolder.getContext().getAuthentication(); var w = Who.of(auth);
            return Map.of("type", auth.getClass().getSimpleName(), "name", auth.getName(), "kind", w.kind, "person", w.person, "app", w.app, "machine", w.machine);
        }
    }

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            var key = server.get(JwtEncoder.class); var browser = server.caller(); PortalDoor.login(browser, "u1");
            var visits = List.of(
                    Map.entry("로그인 안 한 방문", server.caller().get("/api/who")),
                    Map.entry("u1의 브라우저", browser.get("/portal/who")),
                    Map.entry("u1의 휴대전화 앱", call(server, key, "u1", CLIENT)),
                    Map.entry("대여소 태블릿에 로그인한 u1", call(server, key, "u1", "station-tablet")),
                    Map.entry("밤마다 도는 통계", call(server, key, "stats-batch", "stats-batch")),
                    Map.entry("자전거 자물쇠", call(server, key, "lock-B17", "lock-gateway")));
            int[] w = {28, 14, 8, 8, 16, 10};
            row(w, "찾아온 손님", "이름 칸", "종류", "사람", "앱", "기계");
            for (var v : visits) row(w, v.getKey(), text(v.getValue(), "name"), text(v.getValue(), "kind"), text(v.getValue(), "person"), text(v.getValue(), "app"), text(v.getValue(), "machine"));
            say("");
            say("# 감사 기록에 이름 칸만 적으면");
            var names = visits.stream().skip(1).map(v -> text(v.getValue(), "name")).toList();
            say("다녀간 이용자 %d명: %s", names.stream().distinct().count(), String.join(", ", names.stream().distinct().toList()));
            var people = visits.stream().map(v -> text(v.getValue(), "person")).filter(s -> !s.equals("-")).distinct().toList();
            say("사람 칸으로 세면 %d명: %s", people.size(), String.join(", ", people));
            say("");
            say("# 스프링이 만든 객체의 종류");
            for (var v : visits) if (!v.getKey().contains("태블릿") && !v.getKey().contains("자물쇠")) row(new int[]{28}, v.getKey(), text(v.getValue(), "type"));
        }
    }

    static Web.Reply call(Web.Server s, JwtEncoder key, String sub, String app) {
        return s.caller().get("/api/who", "Authorization", "Bearer " + Mint.token(key, t -> { t.sub = sub; t.client = app; }));
    }
    static String text(Web.Reply r, String field) {
        var m = java.util.regex.Pattern.compile("\"" + field + "\":\"([^\"]*)\"").matcher(r.body());
        return m.find() && !m.group(1).isEmpty() ? m.group(1) : "-";
    }
}
