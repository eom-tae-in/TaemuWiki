package moduta;

/** 최초 성공의 결과. 재전송에도 이 값을 그대로 돌려줘요. 지금 상태가 아니라 그때의 상태예요. */
public record Approved(String approvalId, String bikeId, int heldVersion, String state) { }
