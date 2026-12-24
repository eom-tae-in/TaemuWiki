package bike.ride;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 무료 60분이 지나면 시작한 10분마다 200원. */
@Component @Profile("ride")
public class FeeRule {
    public static final String VERSION = "2026-05";
    public static final int WON = 200;
    static final long FREE = 60 * 60;

    // #region blocks
    /** 지금까지 시작한 유료 구간의 수. 반납을 알면 반납한 때까지만 세요. */
    public int blocks(long startedAt, Long returnedAt, long now) {
        long end = returnedAt != null && returnedAt < now ? returnedAt : now;
        return started(Math.max(0, end - startedAt - FREE));
    }
    protected int started(long over) { return over == 0 ? 0 : (int) (1 + (over - 1) / 600); }
    // #endregion
}
