package ch20.leaky.rental;

//#region leak
/** 문은 있는데, 속의 모양(RentalRow)을 그대로 내줘요. */
public interface Rentals {
    RentalRow find(String id);
}
//#endregion
