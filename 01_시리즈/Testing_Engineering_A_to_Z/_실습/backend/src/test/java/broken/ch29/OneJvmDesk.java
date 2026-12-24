package broken.ch29;

import bike.approval.*;
import bike.approval.Refused.Code;
import org.springframework.transaction.support.TransactionTemplate;

/** 결함: 자바의 잠금으로만 막아요. 서버가 둘이면 잠금도 둘이에요. */
public class OneJvmDesk extends ApprovalDesk {
    private final broken.ch28.UncheckedDesk inner;
    private final TransactionTemplate tx;
    public OneJvmDesk(ApprovalAttempt attempt, AttemptLog log, broken.ch28.UncheckedDesk inner, TransactionTemplate tx) {
        super(attempt, log); this.inner = inner; this.tx = tx;
    }

    // #region wrong
    @Override public synchronized Approval approve(ApproveCommand c) {
        return tx.execute(status -> inner.approve(c));     // 확인하고 바꾸는 일을 한 명씩
    }
    // #endregion
}
