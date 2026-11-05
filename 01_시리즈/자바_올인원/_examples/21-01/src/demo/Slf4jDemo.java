package demo;

import org.slf4j.*;

// SLF4J: 코드는 API(slf4j-api)만 보고, 실제로 찍는 건 클래스 경로의 바인딩
public class Slf4jDemo {
    private static final Logger log = LoggerFactory.getLogger(Slf4jDemo.class);
    public static void main(String[] a) {
        System.err.println("팩토리: " + LoggerFactory.getILoggerFactory().getClass().getName());
        log.info("주문 {} 접수, 금액 {}", "A-17", 12000);
        log.debug("디버그 {}", "상세");
    }
}
