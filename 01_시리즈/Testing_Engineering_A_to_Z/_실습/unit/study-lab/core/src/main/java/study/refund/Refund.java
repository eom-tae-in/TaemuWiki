package study.refund;

import study.charge.Rental;

/** 받은 돈보다 많이 돌려주지 않아요. */
public class Refund {
    // #region refund
    public static long accept(Rental rental, long charged, long won) {
        if (won > charged) throw new RefundRejected("OVER_CHARGED", rental.id(), charged, won);
        return charged - won;
    }
    // #endregion
}
