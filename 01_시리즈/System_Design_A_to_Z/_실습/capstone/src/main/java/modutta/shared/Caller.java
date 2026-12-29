package modutta.shared;

/** 확인된 요청자예요. 지역과 사용자는 요청 본문이 아니라 신분증에서만 와요. */
public record Caller(String tenant, String user, Role role) {
    public enum Role { RIDER, OPERATOR }
}
