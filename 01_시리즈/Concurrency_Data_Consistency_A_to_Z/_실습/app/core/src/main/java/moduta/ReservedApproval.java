package moduta;

import java.util.Optional;
import moduta.CommandRecords.State;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 먼저 예약하는 흐름: "처리 중"을 적어 두고 일한 뒤, 승인과 같은 트랜잭션에서 "성공"으로 바꿔요. */
@Service
@ConditionalOnProperty(name = "moduta.flow", havingValue = "reserve")
public class ReservedApproval implements ApprovalFlow {
    static final long WAIT_NANOS = 2_000_000_000L;                 // 처리 중이면 2초까지만 기다려요
    private final Permissions permissions; private final CommandRecords records; private final Facts facts;
    private final Approver approver; private final TransactionTemplate tx;
    ReservedApproval(Permissions p, CommandRecords r, Facts f, Approver a, PlatformTransactionManager m) {
        permissions = p; records = r; facts = f; approver = a; tx = new TransactionTemplate(m);
    }

    // #region flow
    public Approved approve(Approve c) {
        permissions.check(c.tenantId(), c.riderId());
        long giveUp = System.nanoTime() + WAIT_NANOS;
        Optional<Approved> done = first(c) ? work(c, 1) : Optional.empty();
        while (done.isEmpty()) {                          // 기록을 보고 정해요
            var row = records.find(c).orElseThrow();
            if (!row.bikeId().equals(c.bikeId()))
                throw new Refused(Refused.Reason.KEY_REUSED);
            if (row.state() == State.SUCCEEDED) return row.approved();
            if (row.state() == State.REFUSED)
                throw new Refused(Refused.Reason.valueOf(row.refusal()));
            if (records.takeOver(c, row.attemptNo()))
                done = work(c, row.attemptNo() + 1);
            else if (System.nanoTime() > giveUp) throw new InProgress();
            else pause();
        }
        return done.get();
    }
    // #endregion
    private boolean first(Approve c) {
        try { records.reserve(c); return true; }
        catch (DuplicateKeyException e) { return false; }           // 이미 온 명령이에요
    }

    // #region work
    /** mine번째 시도. 비어 있으면 "기록을 다시 보세요"예요. */
    private Optional<Approved> work(Approve c, int mine) {
        try {
            Integer pinned = records.find(c).orElseThrow().seen();
            int seen = pinned != null ? pinned : facts.availableVersion(c);
            records.pin(c, mine, seen);
            return Optional.ofNullable(tx.execute(s -> {
                var done = approver.attempt(c, seen);
                if (records.succeed(c, mine, done)) return done;
                s.setRollbackOnly();              // 누가 넘겨받았어요. 내 변경은 취소
                return null;
            }));
        } catch (RuntimeException e) {
            switch (Failure.of(e)) {
                case LOST -> records.end(c, mine, State.REFUSED, whyLost(c));
                case TRANSIENT -> records.end(c, mine, State.RETRYABLE, null);
                case UNKNOWN -> { }               // 커밋됐을 수도 있으니 그대로 둬요
                case OTHER -> {
                    if (e instanceof Refused r)
                        records.end(c, mine, State.REFUSED, r.reason.name());
                    else {
                        records.end(c, mine, State.RETRYABLE, null);
                        throw e;
                    }
                }
            }
            return Optional.empty();
        }
    }
    // #endregion
    private String whyLost(Approve c) {
        try { facts.availableVersion(c); return Refused.Reason.BIKE_CHANGED.name(); }
        catch (Refused r) { return r.reason.name(); }
    }
    private static void pause() {
        try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new InProgress(); }
    }

    public CommandStatus find(String tenantId, String riderId, String key) {
        permissions.check(tenantId, riderId);
        return records.find(new Approve(tenantId, riderId, key, null)).map(r -> switch (r.state()) {
            case SUCCEEDED -> new CommandStatus(CommandStatus.State.SUCCEEDED, r.approved(), null);
            case REFUSED -> new CommandStatus(CommandStatus.State.REFUSED, null, r.refusal());
            case PROCESSING, RETRYABLE -> new CommandStatus(CommandStatus.State.PROCESSING, null, null);
        }).orElse(new CommandStatus(CommandStatus.State.NOT_FOUND, null, null));
    }
}
