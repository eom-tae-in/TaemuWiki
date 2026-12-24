package study.desk;

import study.charge.Rental;
import study.time.UsageFee;

import java.time.Clock;

/** 순서만 정해요. 계산은 UsageFee에, 저장과 장치는 받은 것에 맡겨요. */
public class ReturnDesk {
    private final UsageFee fee;
    private final Ledger ledger;
    private final Lock lock;

    // #region desk
    public ReturnDesk(Clock clock, Ledger ledger, Lock lock) {
        this.fee = new UsageFee(clock);
        this.ledger = ledger;
        this.lock = lock;
    }

    public long giveBack(Rental rental) {
        long won = fee.won(rental);
        ledger.write(rental.id(), won);        // 먼저 적고
        lock.close(rental.id());               // 그다음 잠가요
        return won;
    }
    // #endregion

    // #region parts
    public interface Ledger { void write(String rentalId, long won); }
    public interface Lock { void close(String rentalId); }
    // #endregion
}
