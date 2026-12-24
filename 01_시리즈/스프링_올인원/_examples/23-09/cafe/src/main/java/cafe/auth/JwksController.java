package cafe.auth;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 출입증을 확인할 공개 키. 비밀이 아니라서 누구나 볼 수 있어요. */
@RestController
public class JwksController {
    private final Map<String, Object> keys;

    public JwksController(RSAKey signingKey) {
        this.keys = new JWKSet(signingKey.toPublicJWK()).toJSONObject();
    }

    @GetMapping("/oauth2/jwks")
    public Map<String, Object> keys() {
        return keys;
    }
}
