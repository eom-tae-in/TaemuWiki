package bike.approval;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** 요청 하나를 처리해요. 지면 되돌린 뒤 새 트랜잭션에서 최신 결과를 다시 봐요. */
@Service
public class ApprovalDesk {
    private final ApprovalAttempt attempt;
    private final AttemptLog log;

    public ApprovalDesk(ApprovalAttempt attempt, AttemptLog log) { this.attempt = attempt; this.log = log; }

    // #region approve
    public Approval approve(ApproveCommand c) {
        try {
            Approval approval = once(c);
            log.write(c, "OK");
            return approval;
        } catch (Refused refused) {
            log.write(c, refused.code.name());
            throw refused;
        }
    }

    private Approval once(ApproveCommand c) {
        try {
            return attempt.tryOnce(c);
        } catch (Refused lost) {
            if (lost.code != Refused.Code.BIKE_UNAVAILABLE) throw lost;
        } catch (DataIntegrityViolationException sameKeyOrVersion) {
            // 유일 제약이 막았어요. 아래에서 누가 먼저 끝냈는지 봐요
        }
        return attempt.readAgain(c);
    }
    // #endregion

    public boolean giveBack(String tenant, String approvalNumber) { return attempt.giveBack(tenant, approvalNumber); }
}
