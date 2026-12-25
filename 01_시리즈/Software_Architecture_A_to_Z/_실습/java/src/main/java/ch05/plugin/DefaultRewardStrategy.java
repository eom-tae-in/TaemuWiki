package ch05.plugin;

/** 언젠가 쓰려고 미리 만든 확장 지점. 구현은 하나뿐이에요. */
public class DefaultRewardStrategy extends AbstractRewardStrategy {
    protected boolean before(java.time.Instant at) { return at.isBefore(java.time.Instant.parse("2026-03-31T15:00:00Z")); }
    protected int base() { return 200; }
    protected int boosted() { return 300; }
}
