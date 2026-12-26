package study;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
class Rentals {
    record View(String tenant, String rentalId, String bike, boolean requested) { }

    private final JdbcTemplate db;
    Rentals(JdbcTemplate db) { this.db = db; }

    private Jwt actor() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof Jwt jwt))
            throw new AccessDeniedException("validated access token required");
        return jwt;
    }

    @PreAuthorize("hasAuthority('SCOPE_rental.read')")
    public Optional<View> read(String tenant, String rental) {
        var who = actor();
        return db.query("""
                SELECT r.tenant,r.rental_id,r.bike,r.requested
                FROM rental r JOIN membership m ON m.tenant=r.tenant
                WHERE r.tenant=? AND r.rental_id=?
                  AND m.issuer=? AND m.subject_id=? AND m.active=TRUE
                  AND (m.app_role='MANAGER'
                    OR (m.app_role='RIDER' AND r.owner_issuer=m.issuer AND r.owner_id=m.subject_id))
                """, (rs,n) -> new View(rs.getString("tenant"), rs.getString("rental_id"),
                rs.getString("bike"), rs.getBoolean("requested")), tenant, rental,
                who.getClaimAsString("iss"), who.getSubject()).stream().findFirst();
    }

    @PreAuthorize("hasAuthority('SCOPE_rental.return')")
    public boolean requestReturn(String tenant, String rental) {
        var who = actor();
        String issuer = who.getClaimAsString("iss");
        return db.update("""
                UPDATE rental SET requested=TRUE
                WHERE tenant=? AND rental_id=? AND owner_issuer=? AND owner_id=?
                  AND EXISTS (SELECT 1 FROM membership m
                              WHERE m.tenant=rental.tenant AND m.active=TRUE
                                AND m.issuer=rental.owner_issuer
                                AND m.subject_id=rental.owner_id AND m.app_role='RIDER')
                """, tenant, rental, issuer, who.getSubject()) == 1;
    }
}
