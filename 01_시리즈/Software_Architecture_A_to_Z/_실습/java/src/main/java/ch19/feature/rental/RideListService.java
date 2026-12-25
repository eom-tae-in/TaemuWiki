package ch19.feature.rental;

class RideListService {
    private final RideRepository rides = new RideRepository();
    java.util.List<RideLine> list() { return rides.lines(); }
}
