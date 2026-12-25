package ch19.slice.showmap;

public class ShowMap {
    record Station(String id, int bikes) { }
    public String get() { return java.util.List.of(new Station("S1", 3)).toString(); }
}
