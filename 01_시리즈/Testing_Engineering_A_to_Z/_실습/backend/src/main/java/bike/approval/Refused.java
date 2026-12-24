package bike.approval;

/** 약속에 적힌 거절. code가 그대로 응답에 실려요. */
public class Refused extends RuntimeException {
    public enum Code { KEY_REUSED, BIKE_UNAVAILABLE, BIKE_CHANGED, BIKE_NOT_FOUND }
    public final Code code;
    public Refused(Code code) { super(code.name()); this.code = code; }
}
