package ch23.invert.rental;

//#region promise
/** 대여가 필요한 것만 적은 약속. 보상이 구현해요. */
public interface PointsOnReceipt {
    int forReturn(String rentalId, java.time.Instant at);
}
//#endregion
