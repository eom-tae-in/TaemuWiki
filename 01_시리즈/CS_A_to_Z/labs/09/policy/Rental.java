public class Rental {
    static String check(String region, int active, int hour) { return Policies.of(region).check(active, hour); }
    static int fee(String region, int minutes) { return Policies.of(region).fee(minutes); }
    static String notice(String region) { return Policies.of(region).notice(); }
}
