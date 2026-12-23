package com.acme;

import com.google.common.collect.ImmutableMap;
import org.slf4j.*;

// 컨테이너에 담을 작은 "주문 서비스". --train이면 준비만 하고 끝난다 (AOT 캐시 학습용)
public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);
    static final String VERSION = "v1";

    public static void main(String[] args) throws Exception {
        ImmutableMap<String, Integer> prices = ImmutableMap.of("책", 12_000, "펜", 1_500);
        long up = System.currentTimeMillis() - ProcessHandle.current().info().startInstant().orElseThrow().toEpochMilli();
        log.info("주문 서비스 {} 준비: PID {}, 사용자 {}, 힙 최대 {} MB, 상품 {}개", VERSION, ProcessHandle.current().pid(), System.getProperty("user.name"), Runtime.getRuntime().maxMemory() >> 20, prices.size());
        System.out.println("시작에 걸린 시간 약 " + up + " ms");
        if (args.length > 0 && args[0].equals("--train")) return;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.println("훅: 하던 요청 마무리·연결 닫기")));
        Thread.sleep(Long.MAX_VALUE);
    }
}
