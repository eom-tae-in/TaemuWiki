package ch19.slice.returnbike;

/** 반납 하나에 필요한 것이 모두 여기 있어요. */
public class ReturnBike {
    record Ride(String id, String station, Integer fee) { }
    private final java.util.Map<String, Ride> table = new java.util.TreeMap<>(java.util.Map.of("R1", new Ride("R1", "S1", null)));

    public String put(String id, int minutes) {
        var r = table.get(id);
        table.put(id, new Ride(id, r.station(), Fee.of(minutes)));
        return table.get(id).fee() + "원";
    }
}
