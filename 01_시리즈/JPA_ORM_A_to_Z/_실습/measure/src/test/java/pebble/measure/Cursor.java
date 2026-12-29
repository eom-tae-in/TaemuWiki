package pebble.measure;

import java.time.Instant;

/** 앞 쪽의 마지막 줄이에요. 첫 쪽은 null이에요. */
record Cursor(Instant startedUtc, String rentalId) {
    static Cursor after(RentalItem last) { return new Cursor(last.startedUtc(), last.rentalId()); }
}
