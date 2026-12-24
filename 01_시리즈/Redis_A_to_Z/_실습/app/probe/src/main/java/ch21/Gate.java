package ch21;

import io.lettuce.core.SetArgs;
import io.lettuce.core.api.sync.RedisCommands;
import lab.*;

import java.util.UUID;

/** 같은 요청을 거르는 문. Redis는 빠른 길일 뿐이고, 판정은 원본이 해요. */
public class Gate {
    final RedisCommands<String, String> redis; final Approvals approvals;
    static final long DOING_MS = 3000;
    Runnable afterMark = () -> { }, afterCommit = () -> { };              // 실험에서 여기서 죽여요
    Gate(RedisCommands<String, String> redis, Approvals approvals) { this.redis = redis; this.approvals = approvals; }

    // #region gate
    String approve(String tenant, String rider, String key, String bike)
            throws Exception {
        String mark = "lab05:{" + tenant + ":" + rider + "}:idem:" + key;
        String seen = redis.get(mark);
        if (seen != null && seen.startsWith("DONE|" + bike + "|"))        // 빠른 길: 끝난 요청
            return seen.substring(("DONE|" + bike + "|").length());
        var onlyMe = SetArgs.Builder.nx().px(DOING_MS);                   // 죽어도 3초 뒤 풀려요
        if (seen != null && seen.startsWith("DOING")
                || seen == null
                   && redis.set(mark, "DOING|" + UUID.randomUUID(), onlyMe) == null)
            return "409 IN_PROGRESS";                                     // 잠시 뒤 다시 물어보세요
        afterMark.run();
        var answer = approvals.approve(tenant, rider, key, bike);         // 원본의 고유 키가 판정해요
        afterCommit.run();
        if (answer.status() == 201)                                       // 확정된 성공만 적어 둬요
            redis.setex(mark, 86_400, "DONE|" + bike + "|" + answer);
        return answer.toString();
    }
    // #endregion
}
