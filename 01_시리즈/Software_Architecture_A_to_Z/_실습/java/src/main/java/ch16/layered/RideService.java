package ch16.layered;

/** 할 수 있는 일의 목록이 곧 이 클래스예요. 규칙은 한 메서드에 모았어요. */
public class RideService {
    public static class Ride { public String id, pass; public int fee; }
    public interface Rides { Ride find(String id); void save(Ride r); }

    private final Rides rides;
    public RideService(Rides rides) { this.rides = rides; }

    //#region service
    public int preview(String id, int minutes) {
        return fee(rides.find(id), minutes);
    }

    public int close(String id, int minutes) {
        Ride ride = rides.find(id);
        ride.fee = fee(ride, minutes);
        rides.save(ride);
        return ride.fee;
    }

    private int fee(Ride ride, int minutes) {
        int free = ride.pass.equals("YEAR") ? 60 : 30;
        return (Math.max(0, minutes - free) + 9) / 10 * 100;
    }
    //#endregion
}
