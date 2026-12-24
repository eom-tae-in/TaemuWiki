package demo;

import org.slf4j.*;

// 5만 건을 찍자마자 끝낸다: halt(즉사) 또는 exit(정상 종료)
public class Crash {
    public static void main(String[] a) {
        Logger log = LoggerFactory.getLogger("order");
        log.info("준비");
        long t = System.nanoTime();
        for (int i = 0; i < 50_000; i++) log.info("주문 {} 처리", i);
        System.out.print((System.nanoTime() - t) / 50_000);
        System.out.flush();
        if (a[0].equals("halt")) Runtime.getRuntime().halt(1); else System.exit(0);
    }
}
