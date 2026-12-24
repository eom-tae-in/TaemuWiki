package demo;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import java.util.concurrent.locks.LockSupport;

// 한 건에 약 0.2 ms 걸리는 느린 출력 (네트워크·느린 디스크 흉내)
public class SlowAppender extends AppenderBase<ILoggingEvent> {
    static int info, warn;
    @Override protected void append(ILoggingEvent e) {
        LockSupport.parkNanos(200_000);
        if (e.getLevel() == Level.WARN) warn++; else info++;
    }
}
