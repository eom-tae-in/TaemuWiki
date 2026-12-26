package capstone.auth;

import capstone.contract.Contract;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.server.authorization.*;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 로그인 하나(기기 하나)의 일생. 갱신 토큰을 한 번만 쓰게 하고, 끝나면 되살아나지 않아요. */
@Component
class Logins extends JdbcOAuth2AuthorizationService {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final Browsers browsers;

    Logins(JdbcTemplate db, RegisteredClientRepository clients, TransactionTemplate tx, Browsers browsers) {
        super(db, clients);
        this.db = db;
        this.tx = tx;
        this.browsers = browsers;
    }

    // #region save
    /** 끝난 로그인에는 새 토큰을 저장하지 않아요. 줄 잠금으로 "끝내기"와 줄을 서요. */
    @Override public void save(OAuth2Authorization a) {
        // 앱이 갱신 토큰을 거두면(RFC 7009) 그 로그인에 딸린 것을 모두 끝내요
        var refresh = a.getRefreshToken();
        if (refresh != null && refresh.isInvalidated()) {
            end(List.of(a.getId()), "갱신 토큰을 거둠");
            return;
        }
        tx.executeWithoutResult(t -> {
            db.update("INSERT INTO login (sid, member, client, device) "
                    + "SELECT ?, ?, ?, ? WHERE NOT EXISTS "
                    + "(SELECT 1 FROM login WHERE sid = ?)", a.getId(),
                    a.getPrincipalName(), a.getRegisteredClientId(),
                    device(a), a.getId());
            var open = db.queryForList("SELECT sid FROM login WHERE sid = ? "
                    + "AND ended_at IS NULL AND started_at > "      // 길어도 90일
                    + "CURRENT_TIMESTAMP - INTERVAL '90' DAY FOR UPDATE", a.getId());
            if (open.isEmpty()) throw gone();
            super.save(told(a));
        });
        browsers.remember(a.getId());
    }
    // #endregion

    // #region told
    /** 앱에 알려 주는 scope도 토큰에 담긴 것과 같게 해요. openid는 ID 토큰을 청하는 말이에요. */
    private static OAuth2Authorization told(OAuth2Authorization a) {
        Authentication who = a.getAttribute(java.security.Principal.class.getName());
        var scopes = AuthConfig.allowed(who, a.getAuthorizedScopes());
        if (a.getAuthorizedScopes().contains("openid")) scopes.add("openid");
        return OAuth2Authorization.from(a).authorizedScopes(scopes).build();
    }
    // #endregion

    // #region find
    /** 갱신 토큰은 찾는 순간 쓴 것이 돼요. 두 번째로 온 쪽은 계열을 닫아요. */
    @Override public OAuth2Authorization findByToken(String token,
                                                     OAuth2TokenType type) {
        var found = super.findByToken(token, type);
        if (!OAuth2TokenType.REFRESH_TOKEN.equals(type)) return found;
        try {
            if (found != null) {
                db.update("INSERT INTO used_refresh (hash, sid) VALUES (?, ?)",
                        hash(token), found.getId());
                return found;
            }
        } catch (DuplicateKeyException e) { /* 같은 순간에 누가 먼저 썼어요 */ }
        db.queryForList("SELECT sid FROM used_refresh WHERE hash = ?",
                String.class, hash(token))
                .forEach(sid -> end(List.of(sid), "갱신 토큰을 다시 씀"));
        return null;
    }
    // #endregion

    // #region end
    /** 로그인을 끝내요. 표에 적는 일과 알릴 일을 한 트랜잭션에 담아요. */
    void end(List<String> sids, String why) {
        tx.executeWithoutResult(t -> {
            var ended = new ArrayList<String>();
            for (String sid : sids)
                if (db.update("UPDATE login SET ended_at = CURRENT_TIMESTAMP, "
                        + "why = ? WHERE sid = ? AND ended_at IS NULL",
                        why, sid) == 1) {
                    db.update("DELETE FROM oauth2_authorization WHERE id = ?", sid);
                    ended.add(sid);
                }
            if (ended.isEmpty()) return;
            for (String target : List.of(Contract.API, Contract.WEB))
                db.update("INSERT INTO outbox (target, sids) VALUES (?, ?)",
                        target, String.join(",", ended));
        });
        sids.forEach(browsers::end);
    }
    // #endregion

    List<String> open(String member) {
        return db.queryForList("SELECT sid FROM login WHERE member = ? AND ended_at IS NULL", String.class, member);
    }
    private static String device(OAuth2Authorization a) {
        OAuth2AuthorizationRequest q = a.getAttribute(OAuth2AuthorizationRequest.class.getName());
        Object name = q == null ? null : q.getAdditionalParameters().get("device");
        if (a.getRegisteredClientId().equals("web")) return "웹 화면";
        return name == null ? "이름 없음" : name.toString().replaceAll("[^\\p{L}\\p{N} _-]", "").strip();
    }
    private static OAuth2AuthenticationException gone() { return new OAuth2AuthenticationException(OAuth2ErrorCodes.INVALID_GRANT); }
    static String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
