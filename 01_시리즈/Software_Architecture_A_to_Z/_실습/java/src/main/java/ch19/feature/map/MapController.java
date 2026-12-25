package ch19.feature.map;

public class MapController {
    private final MapService service = new MapService();
    public String get() { return service.show().toString(); }
}
