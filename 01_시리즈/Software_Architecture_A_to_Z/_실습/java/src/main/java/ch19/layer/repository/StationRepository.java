package ch19.layer.repository;

import ch19.layer.model.Station;

public class StationRepository {
    public java.util.List<Station> all() { return java.util.List.of(new Station("S1", 3)); }
}
