package ch19.feature.map;

class MapService {
    private final StationRepository stations = new StationRepository();
    java.util.List<Station> show() { return stations.all(); }
}
