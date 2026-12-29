package pebble.measure;

import java.time.Instant;

/** 화면에 나가는 한 줄이에요. 어떤 방법으로 읽어도 이 다섯 값이 같은 순서로 나와야 해요. */
public record RentalItem(String rentalId, Instant startedUtc, String stationName, int feeKrw, long paidKrw) {}
