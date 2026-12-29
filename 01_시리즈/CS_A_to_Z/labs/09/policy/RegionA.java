public class RegionA implements RentalPolicy {
    public String check(int active, int hour) { return active < 1 ? "가능" : "한 대까지예요"; }
    public int fee(int minutes) { return minutes * 100; }
    public String notice() { return "1분에 100원이에요."; }
}
