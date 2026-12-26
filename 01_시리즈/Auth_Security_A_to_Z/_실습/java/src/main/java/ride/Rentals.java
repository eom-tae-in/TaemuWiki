package ride;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

/** 대여를 읽고 반납을 요청해요. 지역, 소속, 소유자를 SQL 조건 하나에서 함께 봐요. */
@Service
public class Rentals {
    public record View(String tenant, String rentalId, String bike, boolean requested) { }

    private final JdbcTemplate db;
    public Rentals(JdbcTemplate db) { this.db = db; }

    /** 검증이 끝난 액세스 토큰의 주인. */
    static Jwt actor() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof Jwt jwt))
            throw new AccessDeniedException("검증한 액세스 토큰이 필요해요");
        return jwt;
    }

    // #region read
    @PreAuthorize("hasAuthority('SCOPE_rental.read')")
    public Optional<View> read(String tenant, String rental) {
        var who = actor();
        return db.query("""
                SELECT r.tenant, r.rental_id, r.bike, r.requested
                  FROM rental r JOIN membership m ON m.tenant = r.tenant
                 WHERE r.tenant = ? AND r.rental_id = ?
                   AND m.issuer = ? AND m.subject_id = ? AND m.active
                   AND (m.app_role = 'MANAGER'
                        OR (m.app_role = 'RIDER'
                            AND r.owner_issuer = m.issuer
                            AND r.owner_id = m.subject_id))
                """, (rs, n) -> new View(rs.getString(1), rs.getString(2),
                                         rs.getString(3), rs.getBoolean(4)),
                tenant, rental, who.getClaimAsString("iss"), who.getSubject())
                .stream().findFirst();
    }
    // #endregion

    // #region request
    @PreAuthorize("hasAuthority('SCOPE_rental.return')")
    public boolean requestReturn(String tenant, String rental) {
        var who = actor();
        return db.update("""
                UPDATE rental SET requested = TRUE
                 WHERE tenant = ? AND rental_id = ?
                   AND owner_issuer = ? AND owner_id = ?
                   AND EXISTS (SELECT 1 FROM membership m
                                WHERE m.tenant = rental.tenant AND m.active
                                  AND m.issuer = rental.owner_issuer
                                  AND m.subject_id = rental.owner_id
                                  AND m.app_role = 'RIDER')
                """, tenant, rental,
                who.getClaimAsString("iss"), who.getSubject()) == 1;
    }
    // #endregion
}
