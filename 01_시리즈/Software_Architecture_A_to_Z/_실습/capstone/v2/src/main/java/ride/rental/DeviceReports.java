package ride.rental;

/** 자물쇠가 알려 온 결과를 받는 문. 같은 결과가 또 와도, 늦게 와도 돼요. */
public interface DeviceReports {
    enum Outcome { UNLOCKED, JAMMED }
    Rides.State accept(String tenant, String command, Outcome outcome);
}
