public class Eligibility {
    static String check(String region, int active, int hour) {
        switch (region) {
            case "B":
                if (hour < 5) return "새벽에는 쉬어요";
                return active < 2 ? "가능" : "두 대까지예요";
            default:
                return active < 1 ? "가능" : "한 대까지예요";
        }
    }
}
