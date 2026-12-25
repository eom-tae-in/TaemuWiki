package ch19.feature.rental;

class ReturnService {
    private final RideRepository rides = new RideRepository();
    Ride close(String id, int minutes) { var r = rides.find(id); var done = new Ride(r.id(), r.station(), Math.max(0, minutes - 30) * 10); rides.save(done); return done; }
}
