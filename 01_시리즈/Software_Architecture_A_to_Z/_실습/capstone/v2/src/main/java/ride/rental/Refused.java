package ride.rental;

/** 대여가 받아들이지 않은 까닭. HTTP는 몰라요. 번호로 바꾸는 일은 web이 해요. */
public class Refused extends RuntimeException {
    public enum Why { NO_RENTAL, NO_COMMAND, KEY_REUSED, REGION_STOPPED, BIKE_NOT_READY, NOT_RIDING, BAD_EVIDENCE, RETURN_CONFLICT }
    private final Why why;
    public Refused(Why why, String words) { super(words); this.why = why; }
    public Why why() { return why; }
}
