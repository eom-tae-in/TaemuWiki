package capstone.auth;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** 외부 계정과 회원의 연결. 제공자는 이 컴퓨터의 가짜예요. 코드 교환은 8부와 9부에서 했고, 여기서는 받은 ID 토큰부터예요. */
@Component
class Social {
    private final JdbcTemplate db;
    private final JwtDecoder decoder;

    Social(JdbcTemplate db, @Value("${ride.outside-url}") String provider) {
        this.db = db;
        var d = NimbusJwtDecoder.withJwkSetUri(provider + "/social/jwks").build();
        d.setJwtValidator(JwtValidators.createDefaultWithValidators(
                new JwtIssuerValidator(provider + "/social"),
                new JwtClaimValidator<List<String>>("aud", a -> a != null && a.contains("our-login-app"))));
        decoder = d;
    }
    Jwt verify(String idToken) {
        try { return decoder.decode(idToken); }
        catch (JwtException | IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED); }
    }
    // #region link
    /** 열쇠는 (제공자, sub)예요. 이메일도 이름도 아니에요. */
    String memberOf(Jwt who) {
        return db.queryForList("SELECT member FROM social_link WHERE issuer = ? "
                        + "AND subject = ?", String.class,
                who.getIssuer().toString(), who.getSubject())
                .stream().findFirst().orElse(null);
    }
    /** 한 외부 계정은 한 회원에게만. 마지막 판단은 표의 기본 키가 해요. */
    String link(Jwt who, String member) {
        try {
            db.update("INSERT INTO social_link (issuer, subject, member) "
                            + "VALUES (?, ?, ?)", who.getIssuer().toString(),
                    who.getSubject(), member);
            return "OK";
        } catch (DuplicateKeyException e) {
            return member.equals(memberOf(who)) ? "이미 연결돼 있어요"
                    : "다른 회원에게 연결된 계정이에요";
        }
    }
    boolean unlink(Jwt who, String member) {
        return db.update("DELETE FROM social_link WHERE issuer = ? AND subject = ? "
                + "AND member = ?", who.getIssuer().toString(), who.getSubject(),
                member) == 1;
    }
    // #endregion
    boolean someoneUses(String email) { return email != null && db.queryForObject("SELECT COUNT(*) FROM member WHERE email = ?", Integer.class, email) > 0; }
}
