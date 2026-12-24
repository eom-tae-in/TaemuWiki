package bike.reward;

import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** 반납 소식을 작업자들에게 나눠 줘요. 소식은 사라질 수 있어요. 빠진 것은 RewardLedger가 찾아요. */
@Component
public class RewardStream {
    public static final String GROUP = "rewards"; static final Duration STUCK = Duration.ofSeconds(30);
    private final StringRedisTemplate redis; private final RewardLedger ledger;
    public RewardStream(StringRedisTemplate redis, RewardLedger ledger) { this.redis = redis; this.ledger = ledger; }
    public static String key(String tenant) { return "lab05:{" + tenant + "}:rides"; }

    public void open(String tenant) { redis.opsForStream().createGroup(key(tenant), ReadOffset.from("0-0"), GROUP); }
    public void tell(RewardLedger.Ride r) { redis.opsForStream().add(key(r.tenant()), Map.of("ride", r.id(), "rider", r.rider())); }

    // #region work
    /** 새 소식을 받아 지급하고, 끝난 것만 확인해요. 처리한 수를 돌려줘요. */
    public int work(String tenant, String me, int most) {
        return pay(tenant, read(tenant, me, most));
    }
    /** 30초 넘게 멈춘 것을 넘겨받아요. 본문이 이미 지워진 것은 돌아오지 않아요. */
    public int takeOver(String tenant, String me, Duration stuck) {
        var ids = redis.opsForStream()
                .pending(key(tenant), GROUP, Range.unbounded(), 100, stuck).stream()
                .map(PendingMessage::getId).toArray(RecordId[]::new);
        if (ids.length == 0) return 0;
        return pay(tenant, redis.<String, String>opsForStream()
                .claim(key(tenant), GROUP, me, stuck, ids));
    }
    // #endregion

    @SuppressWarnings("unchecked")
    public List<MapRecord<String, String, String>> read(String tenant, String me, int most) {
        return redis.<String, String>opsForStream().read(Consumer.from(GROUP, me), StreamReadOptions.empty().count(most).block(Duration.ofMillis(100)), StreamOffset.create(key(tenant), ReadOffset.lastConsumed()));
    }
    private int pay(String tenant, List<MapRecord<String, String, String>> got) {
        for (var m : got) {
            ledger.pay(new RewardLedger.Ride(tenant, m.getValue().get("ride"), m.getValue().get("rider")));
            redis.opsForStream().acknowledge(key(tenant), GROUP, m.getId());
        }
        return got.size();
    }
}
