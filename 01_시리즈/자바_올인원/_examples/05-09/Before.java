import java.time.Instant;

/** "상태 enum + nullable 필드" 모델: 만들 수 있는 조합 중 몇 개가 올바를까? */
public class Before {
    enum Status { PENDING, PAID, SHIPPED, CANCELLED }

    static final class Order {
        Status status;
        Instant paidAt;          // PAID, SHIPPED일 때만 있어야 함
        String trackingNo;       // SHIPPED일 때만 있어야 함
        String cancelReason;     // CANCELLED일 때만 있어야 함
    }

    static boolean valid(Order o) {
        return switch (o.status) {
            case PENDING   -> o.paidAt == null && o.trackingNo == null && o.cancelReason == null;
            case PAID      -> o.paidAt != null && o.trackingNo == null && o.cancelReason == null;
            case SHIPPED   -> o.paidAt != null && o.trackingNo != null && o.cancelReason == null;
            case CANCELLED -> o.trackingNo == null && o.cancelReason != null;      // 결제 후 취소도 있으니 paidAt은 자유
        };
    }

    public static void main(String[] args) {
        int total = 0, ok = 0;
        for (Status s : Status.values())
            for (int mask = 0; mask < 8; mask++) {          // 세 필드 각각 null / 값 있음
                Order o = new Order();
                o.status = s;
                o.paidAt = (mask & 1) != 0 ? Instant.EPOCH : null;
                o.trackingNo = (mask & 2) != 0 ? "TRK-1" : null;
                o.cancelReason = (mask & 4) != 0 ? "고객 요청" : null;
                total++;
                if (valid(o)) ok++;
            }
        System.out.println("만들 수 있는 모양: " + total + "가지, 그중 올바른 모양: " + ok + "가지");
        System.out.println("→ " + (total - ok) + "가지는 '있어서는 안 되는 상태'인데 컴파일러는 막지 못해요");

        Order bad = new Order();
        bad.status = Status.CANCELLED;
        bad.cancelReason = "고객 요청";
        bad.trackingNo = "TRK-999";                          // 취소됐는데 송장이 있음
        System.out.println("취소+송장 주문 valid? " + valid(bad) + "  ← 그래도 객체는 아무 문제 없이 만들어져요");
    }
}
