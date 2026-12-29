package pebble.bike;

/** 다른 사람이 먼저 확보한 자전거예요. API에서는 409 BIKE_UNAVAILABLE이 돼요. */
public class BikeUnavailableException extends RuntimeException {
    public BikeUnavailableException(BikeId id) { super("이미 확보된 자전거예요: " + id); }
}
