package ch19.layer.repository;

import ch19.layer.model.Ride;
import ch19.layer.model.RideLine;

public class RideRepository {
    private final java.util.Map<String, Ride> table = new java.util.TreeMap<>(java.util.Map.of("R1", new Ride("R1", "S1", null)));
    public Ride find(String id) { return table.get(id); }
    public void save(Ride r) { table.put(r.id(), r); }
    public java.util.List<RideLine> lines() { return table.values().stream().map(r -> new RideLine(r.id(), r.station())).toList(); }
}
