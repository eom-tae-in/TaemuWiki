package ch05;

import static kit.Kit.*;
import static ride.Ride.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import kit.Web;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ride.Mint;
import ride.Ride;
import ride.Store;

/** 같은 거짓말을 다섯 자리에 적어 보내요. u1이 u2의 R2를 보려고 해요. */
public class WhoSaysSo {
    static final String R2 = "/api/tenants/A/rentals/R2";

    // #region forge
    /** 토큰의 가운데 칸을 열어 sub를 u2로 바꾸고, 서명은 그대로 붙여요. */
    static String edited(String token) {
        String[] part = token.split("\\.");
        String body = new String(Base64.getUrlDecoder().decode(part[1]),
                StandardCharsets.UTF_8).replace("\"u1\"", "\"u2\"");
        String again = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(body.getBytes(StandardCharsets.UTF_8));
        return part[0] + "." + again + "." + part[2];
    }
    // #endregion

    public static void main(String[] args) {
        try (var server = Web.start(Ride.class)) {
            var key = server.get(JwtEncoder.class); var db = server.get(JdbcTemplate.class);
            String mine = Mint.access(key, "u1", READ); var u1 = server.caller().with(mine);
            int[] w = {34, 6, 40};
            row(w, "거짓말을 적은 자리", "답", "서버가 한 일");
            row(w, "주소의 대여 번호를 R2로", u1.get(R2).status(), "DB에서 주인이 u2인 것을 봄");
            row(w, "머리글 X-User-Id: u2", u1.get(R2, "X-User-Id", "u2").status(), "그 머리글을 읽지 않음");
            row(w, "주소 끝에 ?userId=u2", u1.get(R2 + "?userId=u2").status(), "그 값을 읽지 않음");
            row(w, "토큰의 sub를 u2로 고침", server.caller().with(edited(mine)).get(R2).status(), "서명이 안 맞아 토큰을 버림");
            row(w, "직접 만든 키로 서명한 u2 토큰", server.caller().with(Mint.access(other(), "u2", READ)).get(R2).status(), "모르는 키라서 버림");
            db.update("UPDATE rental SET owner_id='u1' WHERE tenant='A' AND rental_id='R2'");
            row(w, "DB의 주인을 u1로 바꿈", u1.get(R2).status(), "DB가 그렇다고 하니 보여 줌");
            Store.reset(db);
        }
    }
    static JwtEncoder other() { return new org.springframework.security.oauth2.jwt.NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableJWKSet<>(new com.nimbusds.jose.jwk.JWKSet(ride.Keys.newKey()))); }
}
