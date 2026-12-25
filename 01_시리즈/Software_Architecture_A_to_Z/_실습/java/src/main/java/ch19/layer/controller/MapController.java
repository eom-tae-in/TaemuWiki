package ch19.layer.controller;

import ch19.layer.service.MapService;

public class MapController {
    private final MapService service = new MapService();
    public String get() { return service.show().toString(); }
}
