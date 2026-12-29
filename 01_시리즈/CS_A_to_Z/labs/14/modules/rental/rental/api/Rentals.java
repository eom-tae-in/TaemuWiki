package rental.api;

/** 다른 모듈이 볼 수 있는 유일한 문이에요. */
public interface Rentals {
    record Held(String region, String bikeId, String approvalId) {}
    int heldCount(String region);
    static Rentals open() { return new rental.internal.Table(); }
}
