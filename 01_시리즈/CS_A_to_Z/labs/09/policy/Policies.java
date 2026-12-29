import java.util.Map;

/** 어떤 지역이 어떤 정책을 쓰는지 아는 유일한 곳이에요. */
public class Policies {
    static final Map<String, RentalPolicy> BY_REGION = Map.of(
            "A", new RegionA(),
            "B", new RegionB());

    static RentalPolicy of(String region) {
        RentalPolicy p = BY_REGION.get(region);
        if (p == null) throw new IllegalArgumentException("정책이 없는 지역: " + region);
        return p;
    }
}
