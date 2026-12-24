package demo;

import org.slf4j.*;

// 코드는 SLF4J API만 본다. 클래스 경로를 바꿔 가며 실행
public class Say {
    private static final Logger log = LoggerFactory.getLogger("com.shop.order");
    public static void main(String[] a) {
        System.out.println("팩토리: " + LoggerFactory.getILoggerFactory().getClass().getName());
        log.info("주문 {} 접수, 금액 {}", "A-17", 12000);
    }
}
