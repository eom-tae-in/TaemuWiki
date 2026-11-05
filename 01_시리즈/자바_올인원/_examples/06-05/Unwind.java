/** 스택 되감기: 맞는 catch를 찾을 때까지 프레임을 하나씩 버리고, 그 사이의 finally는 실행해요 */
public class Unwind {
    static void checkQty(int qty) {
        System.out.println("    4) checkQty 진입 (qty=" + qty + ")");
        if (qty < 0) throw new IllegalStateException("수량이 음수예요: " + qty);
        System.out.println("    checkQty 정상 종료");                     // 실행 안 됨
    }
    static void reserve(int qty) {
        System.out.println("   3) reserve 진입");
        checkQty(qty);
        System.out.println("   reserve: 재고 차감");                       // 실행 안 됨
    }
    static void placeOrder(int qty) {
        System.out.println("  2) placeOrder 진입");
        try {
            reserve(qty);
            System.out.println("  placeOrder: 결제 진행");                 // 실행 안 됨
        } finally {
            System.out.println("  5) placeOrder의 finally: 주문 잠금 해제"); // 되감기 중에 실행
        }
    }
    public static void main(String[] args) {
        System.out.println(" 1) main 진입");
        try {
            placeOrder(-3);
            System.out.println(" main: 주문 완료");                       // 실행 안 됨
        } catch (IllegalStateException e) {
            System.out.println(" 6) main의 catch: " + e.getMessage());
            System.out.println("    예외가 기억하는 스택(만들어진 곳부터):");
            for (StackTraceElement f : e.getStackTrace())
                if (f.getClassName().equals("Unwind")) System.out.println("      at " + f.getMethodName() + ":" + f.getLineNumber());
        }
        System.out.println(" 7) main 계속 진행");
    }
}
