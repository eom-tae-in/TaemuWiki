package cafe.support;

import cafe.notification.Notifier;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Primary;

/** 보낸 알림을 모아 두고, 시키면 실패하는 알림 회사. */
@TestComponent
@Primary
public class FakeNotifier implements Notifier {
    private final List<Sent> sent = new CopyOnWriteArrayList<>();
    private final Set<Long> broken = ConcurrentHashMap.newKeySet();

    @Override
    public void send(UUID key, Long memberId, String message) {
        sent.add(new Sent(memberId, message));
        if (broken.contains(memberId)) {
            throw new IllegalStateException("알림 회사가 거절했어요");
        }
    }

    public void breakFor(Long memberId) {
        broken.add(memberId);
    }

    public List<String> messagesTo(Long memberId) {
        return sent.stream().filter(s -> s.memberId().equals(memberId)).map(Sent::message).toList();
    }

    private record Sent(Long memberId, String message) {
    }
}
