package demo;

import org.slf4j.*;

// 예외를 남기는 네 가지
public class Exc {
    public static void main(String[] a) {
        Logger log = LoggerFactory.getLogger("pay");
        Exception e = new IllegalStateException("잔액 부족", new RuntimeException("DB 응답: balance=0"));
        System.out.println("(1) error(\"실패 \" + e)");        log.error("실패 " + e);
        System.out.println("(2) error(\"실패 {}\", e)");       log.error("실패 {}", e);
        System.out.println("(3) error(\"{} 실패\", id, e)");   log.error("{} 실패", "A-17", e);
        System.out.println("(4) error(\"{} 실패: {}\", id, e)"); log.error("{} 실패: {}", "A-17", e);
    }
}
