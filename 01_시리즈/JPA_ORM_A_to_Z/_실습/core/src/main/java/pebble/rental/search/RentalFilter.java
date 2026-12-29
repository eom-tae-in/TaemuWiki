package pebble.rental.search;

import java.time.Instant;

import pebble.rental.RideState;

// #region filter
/** 선택 조건 다섯 가지예요. 지역은 선택이 아니라서 여기에 넣지 않았어요. */
public record RentalFilter(String stationId, String riderId, RideState rideState,
                           Period startedIn, boolean unpaidOnly) {

    public record Period(Instant from, Instant until) {
        public Period {
            if (!from.isBefore(until))
                throw new IllegalArgumentException("시작은 끝보다 앞이어야 해요");
        }
    }

    public static RentalFilter none() {
        return new RentalFilter(null, null, null, null, false);
    }
}
// #endregion
