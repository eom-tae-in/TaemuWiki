package moduta;

/** 업무 명령: 이 회원이 이 자전거를 빌리려고 해요. key는 같은 명령의 재전송을 알아보는 멱등 키예요. */
public record Approve(String tenantId, String riderId, String key, String bikeId) {
    static final String NAME = "APPROVE";
}
