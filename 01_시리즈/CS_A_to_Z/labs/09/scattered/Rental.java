public class Rental {
    static String check(String region, int active, int hour) { return Eligibility.check(region, active, hour); }
    static int fee(String region, int minutes) { return Fee.of(region, minutes); }
    static String notice(String region) { return Notice.of(region); }
}
