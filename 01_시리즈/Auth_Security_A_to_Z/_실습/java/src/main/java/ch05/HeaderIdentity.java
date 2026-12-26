package ch05;

import static kit.Kit.*;

import java.util.Map;
import kit.Boot;
import kit.Web;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;

/** 일부러 깬 판: 게이트웨이가 적어 준다는 머리글을 누가 적었는지 안 봐요. */
public class HeaderIdentity {
    static final Map<String, String> MEMO = Map.of("u1", "u1의 B17", "u2", "u2의 B28");

    @Boot @RestController
    static class App {
        @Bean SecurityFilterChain open(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }
        // #region wrong
        /** "게이트웨이가 로그인을 확인하고 X-User-Id를 붙여 주기로 했어요" */
        @GetMapping("/mine")
        String mine(@RequestHeader("X-User-Id") String user) {
            return MEMO.get(user);
        }
        // #endregion
        // #region right
        /** 보낸 쪽이 게이트웨이인지 먼저 확인하고, 아니면 받지 않아요. */
        @GetMapping("/mine-checked")
        String checked(@RequestHeader("X-User-Id") String user,
                       @RequestHeader(value = "X-Gateway-Proof", required = false) String p) {
            boolean fromGateway = p != null && java.security.MessageDigest.isEqual(
                    p.getBytes(), PROOF.getBytes());     // 진짜로는 상호 TLS나 서명한 토큰
            if (!fromGateway) throw new org.springframework.web.server
                    .ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED);
            return MEMO.get(user);
        }
        // #endregion
    }
    static final String PROOF = java.util.UUID.randomUUID().toString();

    public static void main(String[] args) {
        try (var server = Web.start(App.class)) {
            var c = server.caller(); int[] w = {44, 6, 20};
            row(w, "보낸 요청", "답", "본문");
            row(w, "게이트웨이가 붙인 u1", c.get("/mine", "X-User-Id", "u1").status(), c.get("/mine", "X-User-Id", "u1").body());
            row(w, "API 주소를 알아낸 사람이 직접 적은 u2", c.get("/mine", "X-User-Id", "u2").status(), c.get("/mine", "X-User-Id", "u2").body());
            row(w, "고친 뒤: 직접 적은 u2", c.get("/mine-checked", "X-User-Id", "u2").status(), "없음");
            row(w, "고친 뒤: 게이트웨이가 붙인 u1", c.get("/mine-checked", "X-User-Id", "u1", "X-Gateway-Proof", PROOF).status(), c.get("/mine-checked", "X-User-Id", "u1", "X-Gateway-Proof", PROOF).body());
        }
    }
}
