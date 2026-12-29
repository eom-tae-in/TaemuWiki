package pebble.bike;

/**
 * 승인이 어디까지 왔는지 알려 주는 자리예요. 평소에는 아무 일도 하지 않아요.
 * 34장의 테스트가 두 요청의 순서를 맞추거나 일부러 실패시킬 때 이 자리를 써요.
 */
public interface ApprovalProbe {

    enum Step { KEY_CHECKED, BIKE_READ, BIKE_HELD, APPROVAL_SAVED }

    default void reached(Step step) {}
}
