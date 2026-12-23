package demo;

import org.slf4j.*;

// SLF4J 2의 유창한 API: 꺼진 로그에서 인자 계산까지 미룰 수 있나
public class Fluent {
    static int computed = 0;
    static String compute() { computed++; return "비싼 값"; }
    static void count(String name, Runnable r) {
        computed = 0;
        for (int i = 0; i < 1000; i++) r.run();
        System.out.printf("%-58s compute() %4d번%n", name, computed);
    }
    public static void main(String[] a) {
        Logger log = LoggerFactory.getLogger("com.shop.order");
        System.out.println("DEBUG 켜짐: " + log.isDebugEnabled() + ", atDebug() = " + log.atDebug().getClass().getSimpleName());
        count("debug(\"{}\", compute())", () -> log.debug("{}", compute()));
        count("atDebug().addArgument(compute()).log(\"{}\")", () -> log.atDebug().addArgument(compute()).log("{}"));
        count("atDebug().addArgument(() -> compute()).log(\"{}\")", () -> log.atDebug().addArgument(() -> compute()).log("{}"));
        log.atInfo().setMessage("결제 실패").addKeyValue("orderId", "A-17").addKeyValue("amount", 12000).log();
        log.atInfo().setMessage("log()를 빠뜨림").addKeyValue("orderId", "A-18");       // 아무것도 안 찍힘
    }
}
