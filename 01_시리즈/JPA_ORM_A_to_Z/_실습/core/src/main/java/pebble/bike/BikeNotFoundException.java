package pebble.bike;

/** 그 지역에 없는 자전거예요. API에서는 404예요. */
public class BikeNotFoundException extends RuntimeException {
    public BikeNotFoundException() { super("이 지역에 없는 자전거예요"); }
}
