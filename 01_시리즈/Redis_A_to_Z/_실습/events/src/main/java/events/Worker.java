package events;

import io.lettuce.core.*;
import io.lettuce.core.api.sync.RedisCommands;

/** 그룹에서 하나씩 읽어 처리하고, 끝난 다음에 확인해요. */
public class Worker {
    public static final String STREAM = "lab05:{A}:events", GROUP = "rewards", DEAD = "lab05:{A}:dead";
    interface Step { void run() throws Exception; }
    final RedisCommands<String, String> redis; final Rewards rewards; final String me;
    Step afterCommit = () -> { };                          // 실험에서 여기서 죽여요
    Worker(RedisCommands<String, String> redis, Rewards rewards, String me) { this.redis = redis; this.rewards = rewards; this.me = me; }

    // #region work
    /** 새 메시지를 읽어 처리해요. 처리한 결과를 돌려줘요. */
    String next() throws Exception {
        var got = redis.xreadgroup(Consumer.from(GROUP, me),
                XReadArgs.Builder.count(1).block(200),
                XReadArgs.StreamOffset.lastConsumed(STREAM));    // >와 같아요
        return got.isEmpty() ? null : handle(got.getFirst());
    }
    String handle(StreamMessage<String, String> m) throws Exception {
        var b = m.getBody();
        String result = rewards.handle("A", b.get("event"), b.get("ride"), "U1",
                Integer.parseInt(b.get("points")));        // 1. 원장에 커밋하고
        afterCommit.run();
        redis.xack(STREAM, GROUP, m.getId());              // 2. 그다음 확인해요
        return result;
    }
    // #endregion

    // #region takeover
    static final int MOST = 3;                             // 이만큼 실패하면 따로 빼요
    /** 오래 확인되지 않은 것을 넘겨받아요. 자꾸 실패하는 것은 격리해요. */
    int takeOver(long idleMs) {
        String cursor = "0-0"; int done = 0;
        do {
            var claimed = redis.xautoclaim(STREAM, new XAutoClaimArgs<String>()
                    .consumer(Consumer.from(GROUP, me))
                    .minIdleTime(idleMs).startId(cursor).count(10));
            for (var m : claimed.getMessages()) {
                try { handle(m); done++; }
                catch (Exception failed) {
                    if (deliveries(m.getId()) >= MOST) setAside(m, failed);
                }
            }
            cursor = claimed.getId();                      // 0-0이 돌아오면 한 바퀴를 다 봤어요
        } while (!cursor.equals("0-0"));
        return done;
    }
    // #endregion

    // #region aside
    void setAside(StreamMessage<String, String> m, Exception why) {
        var body = new java.util.LinkedHashMap<>(m.getBody());
        body.put("from", m.getId()); body.put("why", why.getClass().getSimpleName());
        redis.multi();
        redis.xadd(DEAD, body);                            // 따로 모아 사람이 보고
        redis.xack(STREAM, GROUP, m.getId());              // 원래 줄은 이어 가게 해요
        redis.exec();
    }
    // #endregion
    long deliveries(String id) {
        return redis.xpending(STREAM, GROUP, Range.create(id, id), Limit.from(1)).getFirst().getRedeliveryCount();
    }
}
