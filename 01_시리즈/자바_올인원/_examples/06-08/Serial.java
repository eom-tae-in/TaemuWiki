import java.util.*;
/** 예외는 Serializable: -Xlint:serial이 알려 주는 것들 */
public class Serial {
    static class Order { long id; List<String> items = new ArrayList<>(); }   // Serializable 아님

    static class OrderFailed extends RuntimeException {      // serialVersionUID 없음
        final Order order;                                   // 직렬화할 수 없는 필드를 통째로 들고 있음
        OrderFailed(Order order) { super("주문 실패"); this.order = order; }
    }
}
