package moduta;

import tools.jackson.databind.ObjectMapper;

/** 반납 보상 이벤트. eventId는 이 소식의 번호, rideId와 rule은 무엇에 대한 보상인지예요. */
// #region event
record Reward(String tenant, String eventId, String rideId, String rule,
              int points, int version) {
// #endregion
    private static final ObjectMapper JSON = new ObjectMapper();
    String body() { return JSON.writeValueAsString(this); }
    static Reward of(String body) { return JSON.readValue(body, Reward.class); }
}
