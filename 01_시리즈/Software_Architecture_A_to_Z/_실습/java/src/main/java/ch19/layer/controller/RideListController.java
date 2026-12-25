package ch19.layer.controller;

import ch19.layer.service.RideListService;

public class RideListController {
    private final RideListService service = new RideListService();
    public String get() { return service.list().toString(); }
}
