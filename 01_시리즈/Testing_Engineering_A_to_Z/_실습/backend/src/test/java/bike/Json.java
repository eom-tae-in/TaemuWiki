package bike;

/** 요청과 응답을 글자 그대로 적어요. 제품 클래스로 만들면 이름이 바뀌어도 함께 바뀌니까요. */
public class Json {
    public static final String B17 = "{\"bikeId\":\"B17\"}";
    public static String code(String code) { return "{\"code\":\"" + code + "\"}"; }
    public static String held(String approvalId) {
        return "{\"approvalId\":\"" + approvalId + "\",\"bikeId\":\"B17\",\"heldVersion\":8,\"state\":\"HELD\"}";
    }
}
