package demo;

import ch.qos.logback.classic.*;
import ch.qos.logback.classic.AsyncAppender;
import org.slf4j.LoggerFactory;

// AsyncAppender의 큐(256칸)가 넘칠 때: INFO 4,750건 + WARN 250건을 한꺼번에
public class Full {
    public static void main(String[] a) {
        LoggerContext ctx = (LoggerContext) LoggerFactory.getILoggerFactory();
        ctx.reset();
        SlowAppender slow = new SlowAppender(); slow.setContext(ctx); slow.start();
        AsyncAppender async = new AsyncAppender(); async.setContext(ctx);
        if (!a[0].equals("-")) async.setDiscardingThreshold(Integer.parseInt(a[0]));
        async.setNeverBlock(Boolean.parseBoolean(a[1]));
        async.setMaxFlushTime(5_000);
        async.addAppender(slow); async.start();
        Logger log = ctx.getLogger("load"); log.setLevel(Level.INFO); log.addAppender(async);
        long t = System.nanoTime();
        for (int i = 0; i < 5_000; i++) { if (i % 20 == 0) log.warn("w{}", i); else log.info("i{}", i); }
        long ms = (System.nanoTime() - t) / 1_000_000;
        ctx.stop();                                                    // 큐를 비우고 멈춤
        System.out.printf("INFO %,5d / 4,750   WARN %3d / 250   호출 쪽 %,5d ms%n", SlowAppender.info, SlowAppender.warn, ms);
    }
}
