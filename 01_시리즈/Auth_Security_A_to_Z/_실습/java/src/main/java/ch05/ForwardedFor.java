package ch05;

import static kit.Kit.*;

import jakarta.servlet.http.HttpServletRequest;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 요청이 어디서 왔는지 적힌 머리글을 누가 적었나요? */
public class ForwardedFor {
    @Boot @RestController
    static class App {
        @Bean SecurityFilterChain open(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
        @GetMapping("/where") String where(HttpServletRequest r) { return r.getRemoteAddr() + " " + r.getScheme() + " " + r.getServerName(); }
    }
    public static void main(String[] args) {
        int[] w = {34, 30};
        row(w, "forward-headers-strategy", "서버가 본 주소");
        for (String[] s : new String[][]{
                {"none", ""},
                {"framework", ""},
                {"native", ""},
                {"native", "server.tomcat.remoteip.internal-proxies=10\\.0\\.0\\.7"}}) {
            var props = s[1].isEmpty() ? new String[]{"server.forward-headers-strategy=" + s[0]} : new String[]{"server.forward-headers-strategy=" + s[0], s[1]};
            try (var server = Web.start(App.class, props)) {
                String seen = server.caller().get("/where", "X-Forwarded-For", "203.0.113.9", "X-Forwarded-Proto", "https", "X-Forwarded-Host", "bank.example.test").body();
                row(w, s[0] + (s[1].isEmpty() ? "" : ", 믿을 중계기 10.0.0.7만"), seen);
            }
        }
    }
}
