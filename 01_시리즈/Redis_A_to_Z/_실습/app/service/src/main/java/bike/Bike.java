package bike;

/** 원본의 한 줄. 버전은 바뀔 때마다 1씩 커져요. */
public record Bike(String tenant, String id, int version, String state) {
    public static final String AVAILABLE = "AVAILABLE", HELD = "HELD";
}
