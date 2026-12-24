package bike.approval;

/** 자전거를 잡았다는 소식. 커밋된 뒤에 자물쇠를 열라고 보내요. */
public record BikeHeld(String tenant, String approvalNumber, String bikeNumber) {}
