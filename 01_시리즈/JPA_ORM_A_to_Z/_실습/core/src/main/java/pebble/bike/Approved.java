package pebble.bike;

/** 승인 결과예요. 재전송해도 처음과 똑같은 값을 돌려줘요. */
public record Approved(String approvalId, String bikeId, int heldVersion) {
    static Approved of(Approval a) { return new Approved(a.getId().getApprovalId(), a.getBikeId(), a.getHeldVersion()); }
}
