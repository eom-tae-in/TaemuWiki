package cafe.notification;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LogNotifier implements Notifier {
    private static final Logger log = LoggerFactory.getLogger(LogNotifier.class);

    @Override
    public void send(UUID key, Long memberId, String message) {
        log.info("알림 → 회원 {}: {}", memberId, message);
    }
}
