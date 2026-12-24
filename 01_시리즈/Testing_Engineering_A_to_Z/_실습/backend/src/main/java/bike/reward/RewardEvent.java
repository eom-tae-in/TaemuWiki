package bike.reward;

/** 반납 보상 이벤트. 받는 쪽이 정말 쓰는 것만 읽어요. */
public record RewardEvent(String eventId, int schema, String tenant, String rideId, String rider, String rule, int points) {
    // #region meaning
    /** 뜻이 같은지 비교할 글자. 필드의 순서가 달라도 뜻은 같아요. */
    public String meaning() {
        return String.join("|", tenant, rideId, rider, rule, String.valueOf(points));
    }
    // #endregion
}
