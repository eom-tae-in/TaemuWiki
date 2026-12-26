package capstone.outside;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import java.util.*;
import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;

/** 바깥 흉내. 자물쇠, 외부 로그인 제공자, 푸시 서비스를 한 프로세스에 모았어요. 진짜 회사나 장치가 아니에요. */
@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)
public class Outside {
    public static void main(String[] args) { SpringApplication.run(Outside.class, args); }
    /** 시험이 붙잡아 보는 가짜라서 모두 열어 둬요. 진짜 서비스는 이러면 안 돼요. */
    @Bean SecurityFilterChain open(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); }

    @RestController @RequestMapping("/lock") static class Lock {
        /** 명령 번호마다 한 번만 움직여요. 두 번째로 온 같은 번호에는 지난 결과를 줘요. */
        private final Map<String, String> done = new ConcurrentHashMap<>();
        private final Map<String, Integer> moved = new ConcurrentHashMap<>();
        private volatile String mode = "ok";
        @PostMapping("/mode/{m}") void mode(@PathVariable String m) { mode = m; }

        // #region command
        @PostMapping("/{bike}/close")
        ResponseEntity<Map<String, String>> close(@PathVariable String bike,
                @RequestParam String key) throws Exception {
            if (mode.equals("down")) return ResponseEntity.status(503).build();
            String result = done.computeIfAbsent(key, k -> {
                moved.merge(bike, 1, Integer::sum);              // 진짜로 움직임
                return mode.equals("jammed") ? "JAMMED" : "LOCKED";
            });
            if (mode.equals("silent")) Thread.sleep(1_500);      // 답만 사라짐
            return ResponseEntity.ok(Map.of("key", key, "result", result));
        }
        /** 명령 번호로 다시 물어요. 움직이지 않아요. */
        @GetMapping("/commands/{key}")
        ResponseEntity<Map<String, String>> ask(@PathVariable String key) {
            if (mode.equals("down")) return ResponseEntity.status(503).build();
            String r = done.get(key);
            return r == null ? ResponseEntity.notFound().build()
                    : ResponseEntity.ok(Map.of("key", key, "result", r));
        }
        // #endregion
        @GetMapping("/moved/{bike}") int moved(@PathVariable String bike) { return moved.getOrDefault(bike, 0); }
    }

    @RestController @RequestMapping("/push") static class Push {
        private final Map<String, List<String>> got = new ConcurrentHashMap<>();
        @PostMapping("/{device}") void take(@PathVariable String device, @RequestBody String text) { got.computeIfAbsent(device, d -> new CopyOnWriteArrayList<>()).add(text); }
        @GetMapping("/{device}") List<String> seen(@PathVariable String device) { return got.getOrDefault(device, List.of()); }
    }

    @RestController @RequestMapping("/social") static class Social {
        private final RSAKey key = new RSAKeyGenerator(2048).keyID("provider-1").generate(); private final String me;
        Social(@Value("${ride.outside-url}") String url) throws JOSEException { me = url + "/social"; }
        @GetMapping("/jwks") Map<String, Object> jwks() { return new JWKSet(key.toPublicJWK()).toJSONObject(); }
        /** 시험이 고른 사람으로 로그인한 것처럼 ID 토큰을 줘요. */
        @GetMapping("/id-token") String idToken(@RequestParam String sub, @RequestParam String email) throws JOSEException {
            var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("provider-1").type(JOSEObjectType.JWT).build(), new JWTClaimsSet.Builder().issuer(me).subject(sub).audience("our-login-app").claim("email", email).issueTime(new Date()).expirationTime(new Date(System.currentTimeMillis() + 60_000)).build());
            jwt.sign(new RSASSASigner(key)); return jwt.serialize();
        }
    }
}
