package capstone.rental;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;

/** 누가 어느 줄을 볼 수 있는지. 한 건, 목록, 보상이 모두 이 조건을 써요. */
@Component
class Policy {
    private final JdbcTemplate db; private final RestClient auth;
    Policy(JdbcTemplate db, @Value("${ride.auth-url}") String url, @Value("${ride.api-secret}") String secret) {
        this.db = db;
        var http = new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300)).build()); http.setReadTimeout(Duration.ofMillis(700));
        auth = RestClient.builder().baseUrl(url).requestFactory(http).defaultHeaders(h -> h.setBasicAuth("ride-rental-api", secret, StandardCharsets.UTF_8)).build();
    }

    // #region sees
    /** 지금 유효한 소속으로만 봐요. 토큰에 적힌 말은 안 믿어요. */
    static final String SEES = """
            (EXISTS (SELECT 1 FROM membership m
                      WHERE m.member = :who AND m.region = r.region
                        AND m.until_at > CURRENT_TIMESTAMP
                        AND (m.role = 'MANAGER'
                             OR (m.role = 'RIDER' AND r.owner = m.member)))
             OR EXISTS (SELECT 1 FROM delegation d
                         WHERE d.operator = :who AND d.region = r.region
                           AND d.approved_by IS NOT NULL
                           AND d.until_at > CURRENT_TIMESTAMP))
            """;
    // #endregion

    boolean is(String role, String who, String region) {
        return db.queryForObject("SELECT COUNT(*) FROM membership WHERE member = ? AND region = ? AND role = ? AND until_at > CURRENT_TIMESTAMP", Integer.class, who, region, role) == 1;
    }
    // #region fresh
    /** 비밀번호를 넣은 지 오래됐으면 다시 로그인하게 해요. 갱신해도 안 바뀌는 값이에요. */
    void fresh(Jwt who, int seconds) {
        Object at = who.getClaim("auth_time");
        long now = System.currentTimeMillis() / 1000;
        if (!(at instanceof Number n) || now - n.longValue() > seconds)
            throw new NeedsLogin(seconds);
        if (!alive(who.getTokenValue())) throw new NeedsLogin(0);
    }
    /** 알림을 기다리지 않고 인가 서버에 지금 물어요. 못 물으면 하지 않아요. */
    private boolean alive(String token) {
        try {
            var said = auth.post().uri("/oauth2/introspect")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body("token=" + token).retrieve().body(Map.class);
            return said != null && Boolean.TRUE.equals(said.get("active"));
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
    }
    // #endregion
    static class NeedsLogin extends RuntimeException { final int seconds; NeedsLogin(int s) { seconds = s; } }

    void audit(String who, String what, String target, String result) { db.update("INSERT INTO audit (who, what, target, result) VALUES (?, ?, ?, ?)", who, what, target, result); }
    static ResponseStatusException hidden() { return new ResponseStatusException(HttpStatus.NOT_FOUND); }
    static <T> T one(List<T> l) { if (l.isEmpty()) throw hidden(); return l.getFirst(); }
}
