package pebble.bike;

import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** 승인 유스케이스예요. 트랜잭션을 열지 않아요. 실패하면 새 트랜잭션으로 처음부터 다시 하려고요. */
@Service
public class ApprovalService {

    private static final int MAX_ATTEMPTS = 3;

    private final ApprovalWork work;
    private final BikeHolder holder;

    /** 확보 방법은 설정으로 골라요: version(기본), conditional, locking */
    ApprovalService(ApprovalWork work, Map<String, BikeHolder> holders, @Value("${pebble.hold-by:version}") String holdBy) {
        this.work = work;
        this.holder = Objects.requireNonNull(holders.get(holdBy), "없는 확보 방법이에요: " + holdBy);
    }

    // #region approve
    public Approved approve(ApproveCommand c) {
        c.rider().requireTenant(c.tenantId());        // 재전송이어도 권한부터 확인해요
        for (int attempt = 1; ; attempt++) {
            try {
                return work.attempt(c, holder);       // 부를 때마다 새 트랜잭션이에요
            } catch (ConcurrencyFailureException
                     | DataIntegrityViolationException e) {
                if (attempt == MAX_ATTEMPTS) throw e; // 졌어요. 처음부터 다시 확인해요
            } catch (BikeUnavailableException e) {
                // 먼저 확보한 사람이 바로 나였을 수도 있어요
                return work.replay(c).orElseThrow(() -> e);
            }
        }
    }
    // #endregion
}
