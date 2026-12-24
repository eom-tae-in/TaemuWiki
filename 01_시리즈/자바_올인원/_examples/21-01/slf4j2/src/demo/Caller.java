package demo;

import org.slf4j.*;

// 호출 위치를 찍는 형식의 비용: 20만 건씩, 버리는 출력으로
public class Caller {
    public static void main(String[] a) {
        Logger log = LoggerFactory.getLogger("com.shop.order");
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 5; round++) {
            long t = System.nanoTime();
            for (int i = 0; i < 200_000; i++) log.info("주문 {} 접수", i);
            best = Math.min(best, (System.nanoTime() - t) / 200_000);
        }
        System.out.println(best);
    }
}
