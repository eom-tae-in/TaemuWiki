package modutta.reward;

import modutta.events.*;
import org.slf4j.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** V3의 보상 소비자. 지급 규칙은 V1과 같은 RewardService예요. 사건이 오는 길만 달라요. */
@Component
@ConditionalOnExpression("'${modutta.events}' == 'kafka' and '${modutta.roles}'.contains('reward')")
class RewardListener {
    private static final Logger log = LoggerFactory.getLogger(RewardListener.class);
    private final RewardService rewards; private final JsonMapper json;
    RewardListener(RewardService rewards, JsonMapper json) { this.rewards = rewards; this.json = json; }

    // #region listen
    @KafkaListener(topics = Topics.RIDES, groupId = "reward")
    void on(String body) {
        RideReturned.read(json, body).ifPresent(e -> {
            var result = rewards.onReturned(e.tenant(), e.eventId(), e.ride(), e.user(), e.bodyHash());
            if (result == RewardService.Result.CONFLICT) log.warn("내용이 다른 사건 {}", e.eventId());
        });                                             // DB 커밋이 끝난 뒤에야 오프셋이 저장돼요
    }
    // #endregion
}
