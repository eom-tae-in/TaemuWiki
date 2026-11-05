package demo;

// System.Logger(JDK 9): JDK 안의 로깅 창구. 뒤에서 누가 받는지는 실행 환경이 정함
public class SysLoggerDemo {
    public static void main(String[] a) {
        System.Logger log = System.getLogger("com.shop.pay");
        System.err.println("구현: " + log.getClass().getName());
        System.err.println("java.logging 모듈 있음: " + ModuleLayer.boot().findModule("java.logging").isPresent());
        log.log(System.Logger.Level.INFO, "결제 {0}원 승인", 12000);
        log.log(System.Logger.Level.DEBUG, "디버그 — 기본으론 안 보임");
    }
}
