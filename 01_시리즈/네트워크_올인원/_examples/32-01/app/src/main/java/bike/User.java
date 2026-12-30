package bike;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.nio.file.*;
import java.security.KeyFactory;
import java.security.interfaces.*;
import java.security.spec.*;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

/** 로그인하면 15분짜리 토큰을 만들어 줘요 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "user")
class User {
    record Login(String user, String password) {}
    final JdbcClient db; final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(Integer.parseInt(env("BCRYPT", "10")));
    final RSAKey key = key("jwt.key", env("KID", "2026-12"));
    final JWKSet open = new JWKSet(Files.exists(Path.of("/keys/old.key")) ? List.of(key, key("old.key", env("OLD_KID", "old"))) : List.of(key));   // 바꾸는 동안은 옛 열쇠도 내줘요
    final JwtEncoder jwt = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));

    User(JdbcClient db) throws Exception { this.db = db; for (var u : new String[]{"mina", "jun"}) db.sql("REPLACE INTO users VALUES (?, ?)").params(u, bcrypt.encode(u + "-pw")).update(); }

    @PostMapping("/login") ResponseEntity<?> login(@RequestBody Login login) {
        var saved = db.sql("SELECT pw FROM users WHERE name = ?").params(login.user()).query(String.class).optional();
        if (saved.isEmpty() || !bcrypt.matches(login.password(), saved.get())) return ResponseEntity.status(401).body("아이디나 비밀번호가 달라요");
        var now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(login.user()).issuer("bike").issuedAt(now).expiresAt(now.plus(Duration.ofMinutes(15))).build();
        var token = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.getKeyID()).build(), claims)).getTokenValue();
        return ResponseEntity.ok(Map.of("access_token", token, "expires_in", 900));
    }

    static String env(String name, String or) { return System.getenv().getOrDefault(name, or); }

    /** 서명에 쓸 비밀 열쇠를 읽어요. 다시 켜도 같은 열쇠라서 이미 나간 토큰이 살아 있어요. 실제로는 열쇠 보관소에서 받아요 */
    static RSAKey key(String file, String name) throws Exception {
        var text = Files.readString(Path.of("/keys/" + file)).replaceAll("-----[^-]*-----|\\s", "");
        var rsa = KeyFactory.getInstance("RSA");
        var secret = (RSAPrivateCrtKey) rsa.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(text)));
        var open = (RSAPublicKey) rsa.generatePublic(new RSAPublicKeySpec(secret.getModulus(), secret.getPublicExponent()));
        return new RSAKey.Builder(open).privateKey(secret).keyID(name).build();
    }

    /** 공개 열쇠. 비밀 열쇠는 빼고 내보내요 */
    @GetMapping("/keys") Map<String, Object> keys() { return open.toJSONObject(); }
}
