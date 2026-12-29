package pebble.bike;

/** 새 승인 번호를 만들어요. 테스트에서는 R1, R2처럼 정해진 순서로 바꿔 껴요. */
public interface ApprovalNumbers {
    String next();
}
