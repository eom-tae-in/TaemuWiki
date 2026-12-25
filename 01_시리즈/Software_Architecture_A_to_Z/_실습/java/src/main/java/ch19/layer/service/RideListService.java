package ch19.layer.service;

import ch19.layer.model.RideLine;
import ch19.layer.repository.RideRepository;

public class RideListService {
    private final RideRepository rides = new RideRepository();
    public java.util.List<RideLine> list() { return rides.lines(); }
}
