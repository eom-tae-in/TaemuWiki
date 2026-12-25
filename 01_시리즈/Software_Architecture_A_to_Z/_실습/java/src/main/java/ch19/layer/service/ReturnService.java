package ch19.layer.service;

import ch19.layer.model.Ride;
import ch19.layer.repository.RideRepository;

public class ReturnService {
    private final RideRepository rides = new RideRepository();
    public Ride close(String id, int minutes) { var r = rides.find(id); var done = new Ride(r.id(), r.station(), Math.max(0, minutes - 30) * 10); rides.save(done); return done; }
}
