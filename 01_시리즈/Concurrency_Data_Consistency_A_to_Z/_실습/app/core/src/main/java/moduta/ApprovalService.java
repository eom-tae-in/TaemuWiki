package moduta;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import moduta.CommandStatus.State;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** 승인 명령 하나를 끝까지 책임져요. 트랜잭션은 여기 없고, 부르는 부품마다 따로 열려요. */
@Service
@ConditionalOnProperty(name = "moduta.flow", havingValue = "history", matchIfMissing = true)
public class ApprovalService implements ApprovalFlow {
    private final Permissions permissions; private final Facts facts; private final Approver approver;
    ApprovalService(Permissions p, Facts f, Approver a) { permissions = p; facts = f; approver = a; }

    // #region approve
    static final int MAX_ATTEMPTS = 3;

    public Approved approve(Approve c) {
        permissions.check(c.tenantId(), c.riderId());     // 결과를 보여 주기 전에 권한부터
        var before = facts.before(c);
        if (before.isPresent()) return before.get();      // 재전송: 최초 결과 그대로
        int seen;
        try { seen = facts.availableVersion(c); }
        catch (Refused e) { return whyNot(c, null, e); }  // 그사이 내 명령이 성공했나요?
        return approveAt(c, seen);
    }

    // #region loop
    /** seen은 끝까지 바꾸지 않아요. 새 번호로 다시 하면 다른 판단이 되니까요. */
    Approved approveAt(Approve c, int seen) {
        for (int attempt = 1; ; attempt++) {
            try {
                return approver.attempt(c, seen);         // 새 트랜잭션, 커밋까지
            } catch (RuntimeException e) {
                switch (Failure.of(e)) {
                    case LOST -> { return whyNot(c, seen, e); }
                    case UNKNOWN -> { return facts.before(c)   // 커밋됐나요?
                            .orElseThrow(() -> new OutcomeUnknown(e)); }
                    case OTHER -> throw e;
                    case TRANSIENT -> {
                        if (attempt == MAX_ATTEMPTS) throw new TryAgain(e);
                        pause(attempt);                   // 쉬었다가 처음부터
                    }
                }
            }
        }
    }

    // #endregion
    // #region why
    /** 새 트랜잭션에서 이유를 찾아요: 내 성공 → 다른 입력 → 남이 빌림 → 그 밖의 변화. */
    private Approved whyNot(Approve c, Integer seen, RuntimeException cause) {
        Optional<Approved> mine = facts.before(c);
        if (mine.isPresent()) return mine.get();
        if (facts.availableVersion(c) != Objects.requireNonNullElse(seen, -1))
            throw new Refused(Refused.Reason.BIKE_CHANGED);
        throw cause;                                      // 경쟁이 아닌 진짜 오류
    }
    // #endregion
    // #endregion

    // #region find
    public CommandStatus find(String tenantId, String riderId, String key) {
        permissions.check(tenantId, riderId);             // 조회도 권한부터
        return facts.succeeded(tenantId, riderId, key)
                .map(a -> new CommandStatus(State.SUCCEEDED, a, null))
                .orElse(new CommandStatus(State.NOT_FOUND, null, null));
    }
    // #endregion

    private static void pause(int attempt) {
        try { Thread.sleep(ThreadLocalRandom.current().nextLong(20L << attempt)); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new TryAgain(e); }
    }
}
