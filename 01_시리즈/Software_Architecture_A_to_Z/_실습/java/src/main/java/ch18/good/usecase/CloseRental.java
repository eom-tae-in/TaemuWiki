package ch18.good.usecase;

import ch18.good.domain.Rental;
import java.time.Instant;

//#region usecase
public final class CloseRental {
    /** 안쪽이 정한 약속. 바깥의 db가 구현해요. */
    public interface Store { Rental load(String id); void save(Rental r); }

    /** 결과도 우리 말로. HTTP의 숫자가 아니에요. */
    public enum Result { CLOSED, CONFLICT }

    private final Store store;
    public CloseRental(Store store) { this.store = store; }

    public Result close(String id, Instant at) {
        try { store.save(store.load(id).close(at)); return Result.CLOSED; }
        catch (IllegalStateException e) { return Result.CONFLICT; }
    }
}
//#endregion
