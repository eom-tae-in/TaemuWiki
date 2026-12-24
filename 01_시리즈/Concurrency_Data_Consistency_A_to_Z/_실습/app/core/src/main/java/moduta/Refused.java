package moduta;

/** 업무 규칙에 따라 확정된 거절. 같은 명령을 그대로 다시 보내도 결과가 바뀌지 않는 것만 여기에 넣어요. */
public class Refused extends RuntimeException {
    public enum Reason { FORBIDDEN, NO_SUCH_BIKE, BIKE_UNAVAILABLE, BIKE_CHANGED, KEY_REUSED }
    public final Reason reason;
    public Refused(Reason reason) { super(reason.name()); this.reason = reason; }
}
