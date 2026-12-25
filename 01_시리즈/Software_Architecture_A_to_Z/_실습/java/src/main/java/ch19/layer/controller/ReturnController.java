package ch19.layer.controller;

import ch19.layer.service.ReturnService;

public class ReturnController {
    private final ReturnService service = new ReturnService();
    public String put(String id, int minutes) { return service.close(id, minutes).fee() + "원"; }
}
