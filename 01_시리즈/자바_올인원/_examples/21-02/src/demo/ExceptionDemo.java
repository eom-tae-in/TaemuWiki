package demo;

import org.slf4j.*;

// 예외를 로그에 남기는 네 가지 방법
public class ExceptionDemo {
    static final Logger log = LoggerFactory.getLogger("pay");
    public static void main(String[] a) {
        Exception e = new IllegalStateException("잔액 부족", new RuntimeException("DB 응답: balance=0"));
        System.err.println("── (1) error(\"실패 \" + e)");
        log.error("주문 A-17 실패 " + e);
        System.err.println("── (2) error(\"실패 {}\", e)");
        log.error("주문 A-17 실패 {}", e);
        System.err.println("── (3) error(\"주문 {} 실패\", id, e)");
        log.error("주문 {} 실패", "A-17", e);
        System.err.println("── (4) error(\"실패: {}\", e.getMessage())");
        log.error("주문 A-17 실패: {}", e.getMessage());
    }
}
