public class RegionB implements RentalPolicy {
    public String check(int active, int hour) {
        if (hour < 5) return "새벽에는 쉬어요";
        return active < 2 ? "가능" : "두 대까지예요";
    }
    public int fee(int minutes) { return Math.max(0, minutes - 10) * 100; }
    public String notice() { return "처음 10분은 무료예요. 0시부터 5시까지는 빌릴 수 없어요."; }
}
