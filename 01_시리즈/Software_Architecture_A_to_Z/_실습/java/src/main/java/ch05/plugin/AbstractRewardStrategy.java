package ch05.plugin;

/** 언젠가 쓰려고 미리 만든 확장 지점. 구현은 하나뿐이에요. */
public abstract class AbstractRewardStrategy implements RewardStrategy {
    public int points(java.time.Instant at) { return before(at) ? base() : boosted(); }
    protected abstract boolean before(java.time.Instant at);
    protected abstract int base();
    protected abstract int boosted();
}
