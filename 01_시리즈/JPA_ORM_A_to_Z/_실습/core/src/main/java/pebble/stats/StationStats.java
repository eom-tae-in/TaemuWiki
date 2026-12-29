package pebble.stats;

/** "A 지역의 대여소별 실적"에 답하는 약속이에요. 구현이 달라도 답은 같아야 해요. */
public interface StationStats {
    Report report(String tenantId, Period period);
}
