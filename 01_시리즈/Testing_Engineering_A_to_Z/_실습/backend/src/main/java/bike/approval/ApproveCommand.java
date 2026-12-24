package bike.approval;

/** 대여를 승인해 달라는 요청. 같은 요청인지는 지역, 사용자, 작업, 키로 알아봐요. */
public record ApproveCommand(String tenant, String rider, String key, String bikeNumber) {
    public static final String OPERATION = "APPROVE";
    public ApproveCommand { bikeNumber = bikeNumber.strip().toUpperCase(java.util.Locale.ROOT); }
    public BikeId bikeId() { return new BikeId(tenant, bikeNumber); }
}
