package capstone.auth;

import capstone.contract.Contract;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

/** 끝난 로그인을 다른 서비스에 알려요. 못 보내면 남겨 두고 다시 보내요. */
@Component
class Outbox {
    volatile boolean on = true;
    private final JdbcTemplate db; private final JwtEncoder pen; private final KeyBook keys; private final String me; private final Map<String, String> doors;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();

    Outbox(JdbcTemplate db, JwtEncoder pen, KeyBook keys, @Value("${ride.auth-url}") String me, @Value("${ride.api-url}") String api, @Value("${ride.web-url}") String web) {
        this.db = db; this.pen = pen; this.keys = keys; this.me = me;
        doors = Map.of(Contract.API, api + "/internal/events", Contract.WEB, web + "/internal/events");
    }

    // #region deliver
    @Scheduled(fixedDelay = 50)
    void deliver() {
        if (!on) return;
        for (var row : db.queryForList("SELECT no, target, sids FROM outbox "
                + "WHERE sent_at IS NULL ORDER BY no LIMIT 50")) {
            String target = row.get("TARGET").toString();
            var sids = List.of(row.get("SIDS").toString().split(","));
            if (send(doors.get(target), sign(target, sids, row.get("NO"))))
                db.update("UPDATE outbox SET sent_at = CURRENT_TIMESTAMP "
                        + "WHERE no = ?", row.get("NO"));
        }
    }
    /** 받는 쪽마다 aud가 달라요. typ가 액세스 토큰과 달라서 API 문은 못 열어요. */
    private String sign(String target, List<String> sids, Object no) {
        var now = Instant.now();
        var head = JwsHeader.with(SignatureAlgorithm.RS256)
                .type(Contract.EVENT_TYPE).keyId(keys.current()).build();
        var body = JwtClaimsSet.builder().issuer(me).audience(List.of(target))
                .id("cut-" + no).issuedAt(now).expiresAt(now.plusSeconds(60))
                .claim(Contract.ENDED, sids).build();
        return pen.encode(JwtEncoderParameters.from(head, body)).getTokenValue();
    }
    // #endregion
    private boolean send(String url, String token) {
        try {
            var q = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(2)).header("Content-Type", "application/" + Contract.EVENT_TYPE).POST(HttpRequest.BodyPublishers.ofString(token)).build();
            return http.send(q, HttpResponse.BodyHandlers.discarding()).statusCode() == 202;
        } catch (Exception e) { return false; }
    }
}
