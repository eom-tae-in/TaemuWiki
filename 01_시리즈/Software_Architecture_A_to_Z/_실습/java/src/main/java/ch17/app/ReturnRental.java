package ch17.app;

import java.time.Instant;

//#region port
/** 들어오는 포트: 밖에서 우리에게 부탁하는 말. */
public interface ReturnRental {
    enum Outcome { CLOSED, SAME, NOT_FOUND, CONFLICT }
    Outcome close(String tenant, String rentalId, Instant at);
}
//#endregion
