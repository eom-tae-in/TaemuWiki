package demo;

import org.slf4j.*;
import java.util.*;
import java.util.concurrent.*;

// 스레드 1개짜리 풀에 요청 세 개를 넘기면 꼬리표는?
public class Mdc {
    public static void main(String[] a) throws Exception {
        Logger log = LoggerFactory.getLogger("order");
        System.out.println("MDC 구현: " + MDC.getMDCAdapter().getClass().getSimpleName());
        try (ExecutorService pool = Executors.newFixedThreadPool(1)) {
            for (String req : List.of("A", "B", "C")) {
                MDC.put("req", req);
                pool.submit(() -> log.info("요청 {}의 일을 풀 스레드가 처리", req)).get();
            }
            MDC.put("req", "D");
            Map<String, String> ctx = MDC.getCopyOfContextMap();
            pool.submit(() -> {
                Map<String, String> old = MDC.getCopyOfContextMap();
                MDC.setContextMap(ctx);
                try { log.info("요청 D의 일을 풀 스레드가 처리 (꼬리표를 복사해 넘김)"); }
                finally { if (old == null) MDC.clear(); else MDC.setContextMap(old); }
            }).get();
        }
    }
}
