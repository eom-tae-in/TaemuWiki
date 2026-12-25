package ch19.feature.rental;

public class RideListController {
    private final RideListService service = new RideListService();
    public String get() { return service.list().toString(); }
}
