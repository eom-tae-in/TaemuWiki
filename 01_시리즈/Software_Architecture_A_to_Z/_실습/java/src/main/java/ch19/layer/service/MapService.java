package ch19.layer.service;

import ch19.layer.model.Station;
import ch19.layer.repository.StationRepository;

public class MapService {
    private final StationRepository stations = new StationRepository();
    public java.util.List<Station> show() { return stations.all(); }
}
