public class Fee {
    static int of(String region, int minutes) {
        if (region.equals("B")) return Math.max(0, minutes - 10) * 100;      // 처음 10분 무료
        return minutes * 100;
    }
}
