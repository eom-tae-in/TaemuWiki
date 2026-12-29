public class RegionC implements RentalPolicy {
    public String check(int active, int hour) { return active < 1 ? "가능" : "한 대까지예요"; }
    public int fee(int minutes) { return Math.min(5_000, minutes * 100); }
    public String notice() { return "1분에 100원이고 하루에 5,000원까지만 받아요."; }
}
