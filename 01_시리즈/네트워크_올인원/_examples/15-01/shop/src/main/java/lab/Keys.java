package lab;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.filter.OncePerRequestFilter;

/** API Key를 발급하고, 확인하고, 폐기해요. 키의 모양은 bike_이름표_비밀 이에요 */
@RestController
public class Keys {
    static class Key { String owner, scope; byte[] hash; Instant expires, used; }

    private static final Map<String, Key> STORE = new ConcurrentHashMap<>();       // 이름표 → 해시. 비밀은 저장하지 않아요
    private static final SecureRandom RANDOM = new SecureRandom();

    @PostMapping("/keys")
    Map<String, String> create(@RequestParam String scope, Authentication who) {
        String id = text(6), secret = text(32);                                    // 비밀은 256비트의 무작위 값이에요
        var key = new Key();
        key.owner = who.getName(); key.scope = scope; key.hash = sha256(secret); key.expires = Instant.now().plus(Duration.ofDays(90));
        STORE.put(id, key);
        return Map.of("key", "bike_" + id + "_" + secret, "memo", "지금만 보여요");
    }

    @GetMapping("/keys")
    List<String> mine(Authentication who) {
        return STORE.entrySet().stream().filter(e -> e.getValue().owner.equals(who.getName()))
            .map(e -> e.getKey() + " " + e.getValue().scope + (e.getValue().used == null ? " 쓴 적 없음" : " 쓴 적 있음")).toList();
    }

    @DeleteMapping("/keys/{id}")
    ResponseEntity<Void> revoke(@PathVariable String id, Authentication who) {
        return STORE.values().removeIf(k -> k == STORE.get(id) && k.owner.equals(who.getName())) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    /** Authorization: Bearer bike_… 를 확인해요 */
    static class KeyFilter extends OncePerRequestFilter {
        private static final SecurityContextRepository KEEP = new RequestAttributeSecurityContextRepository();

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain next) throws ServletException, IOException {
            String header = req.getHeader("Authorization");
            if (header == null || !header.startsWith("Bearer bike_")) { next.doFilter(req, res); return; }
            String[] part = header.substring("Bearer bike_".length()).split("_", 2);
            Key key = part.length == 2 ? STORE.get(part[0]) : null;
            if (key == null || !MessageDigest.isEqual(key.hash, sha256(part[1])) || key.expires.isBefore(Instant.now())) {      // 걸린 시간이 새지 않게 견줘요
                res.setHeader("WWW-Authenticate", "Bearer error=\"invalid_token\""); res.setStatus(401); return;
            }
            key.used = Instant.now();
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(key.owner, null, List.of(new SimpleGrantedAuthority("SCOPE_" + key.scope))));
            SecurityContextHolder.setContext(context);
            KEEP.saveContext(context, req, res);                                   // 빼먹으면 403과 404가 모두 401로 바뀌어요
            next.doFilter(req, res);
        }
    }

    private static String text(int bytes) {                                        // 주소와 헤더에 그대로 쓸 수 있는 글자로 바꿔요
        byte[] b = new byte[bytes]; RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }
    private static byte[] sha256(String s) {
        try { return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
