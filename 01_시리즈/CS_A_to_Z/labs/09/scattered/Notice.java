public class Notice {
    static String of(String region) {
        if (region.equals("B")) return "처음 10분은 무료예요. 0시부터 5시까지는 빌릴 수 없어요.";
        return "1분에 100원이에요.";
    }
}
