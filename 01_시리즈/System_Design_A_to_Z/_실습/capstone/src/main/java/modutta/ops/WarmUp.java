package modutta.ops;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** 손님을 받기 전에 몸을 풀어요. ApplicationRunner가 끝나야 준비 검사가 "됐다"고 답해요. */
@Component
@ConditionalOnExpression("${modutta.warm-up.rounds:0} > 0")
class WarmUp implements ApplicationRunner {
    private final Environment env; private final int rounds; private final String token;
    WarmUp(Environment env, @Value("${modutta.warm-up.rounds}") int rounds, @Value("${modutta.warm-up.token}") String token) {
        this.env = env; this.rounds = rounds; this.token = token;
    }
    // #region warm
    public void run(ApplicationArguments args) {
        var me = RestClient.create("http://127.0.0.1:"
            + env.getProperty("local.server.port"));    // 내 주소
        for (int i = 0; i < rounds; i++)            // 없는 자전거라 404로 끝나고, 아무것도 안 남아요
            me.post().uri("/v1/ride-intents")
              .header("Authorization", "Bearer " + token)
              .header("Idempotency-Key", "warm-" + i)
              .contentType(MediaType.APPLICATION_JSON)
              .body(Map.of("bike_id", "NONE"))
              .exchange((q, a) -> a.getStatusCode());
    }
    // #endregion
}
