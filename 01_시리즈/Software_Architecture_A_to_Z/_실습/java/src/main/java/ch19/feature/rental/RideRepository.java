package ch19.feature.rental;

class RideRepository {
    private final java.util.Map<String, Ride> table = new java.util.TreeMap<>(java.util.Map.of("R1", new Ride("R1", "S1", null)));
    Ride find(String id) { return table.get(id); }
    void save(Ride r) { table.put(r.id(), r); }
    java.util.List<RideLine> lines() { return table.values().stream().map(r -> new RideLine(r.id(), r.station())).toList(); }
}
