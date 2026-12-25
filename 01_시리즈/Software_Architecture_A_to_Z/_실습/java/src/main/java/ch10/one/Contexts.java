package ch10.one;

/** 다섯 담당이 한 Bike를 고쳐요. */
public class Contexts {
    public static class Rental {
        public boolean open(Bike b, String rider) { if (!b.status.equals("AVAILABLE")) return false; b.status = "RENTED"; b.renter = rider; return true; }
        public void close(Bike b, String station) { b.status = "AVAILABLE"; b.renter = null; b.station = station; }
    }
    public static class Repair {
        public void take(Bike b, String note) { b.status = "REPAIR"; b.repairNote = note; }
        public void finish(Bike b) { b.status = "AVAILABLE"; b.repairNote = null; }
    }
    public static class Device {
        public void report(Bike b, double lat, double lon, int battery) { b.lat = lat; b.lon = lon; b.battery = battery; if (battery < 10) b.status = "REPAIR"; }
    }
    public static class Map {
        public String label(Bike b) { b.mapLabel = b.status.equals("AVAILABLE") ? "대여 가능" : "이용 중"; return b.mapLabel + " " + b.lat + "," + b.lon + " " + b.station; }
    }
    public static class Reward {
        public int points(Bike b) { return b.pointsPerReturn; }
    }
}
