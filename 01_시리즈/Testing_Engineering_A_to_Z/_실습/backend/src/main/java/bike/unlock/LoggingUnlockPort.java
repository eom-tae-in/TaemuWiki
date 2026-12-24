package bike.unlock;

import org.slf4j.*;
import org.springframework.stereotype.Component;

/** 실습용. 보냈다고 적기만 해요. */
@Component
class LoggingUnlockPort implements UnlockPort {
    private static final Logger log = LoggerFactory.getLogger(LoggingUnlockPort.class);
    @Override public void send(String commandId, String bikeNumber) { log.info("자물쇠 열기 명령 {} {}", commandId, bikeNumber); }
}
