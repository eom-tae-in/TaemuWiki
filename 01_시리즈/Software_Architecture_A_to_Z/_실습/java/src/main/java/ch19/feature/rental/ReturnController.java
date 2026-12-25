package ch19.feature.rental;

public class ReturnController {
    private final ReturnService service = new ReturnService();
    public String put(String id, int minutes) { return service.close(id, minutes).fee() + "원"; }
}
