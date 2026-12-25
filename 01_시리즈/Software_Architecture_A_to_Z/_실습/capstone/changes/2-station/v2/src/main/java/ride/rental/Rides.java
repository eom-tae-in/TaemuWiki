package ride.rental;

import java.time.Instant;

/** 이용자가 대여에 부탁할 수 있는 일. */
public interface Rides {
    Ride request(String tenant, String rider, String key, String bike);
    Ride giveBack(String tenant, String rider, String rental, Instant lockedAt, String station);
    Ride see(String tenant, String rider, String rental);

    enum State { UNLOCKING, RIDING, UNKNOWN, FAILED, RETURNED }
    record Ride(String rental, String command, String bike, State state, Instant returnedAt, String station) { }
}
