package pebble.rental.search;

import java.time.Instant;

import pebble.rental.RideState;

/** 검색 결과 한 줄이에요. 엔티티가 아니라서 바꿔도 저장되지 않아요. */
public record RentalRow(String rentalId, String stationName, String riderId,
                        Instant startedUtc, RideState rideState, Integer feeKrw) {}
