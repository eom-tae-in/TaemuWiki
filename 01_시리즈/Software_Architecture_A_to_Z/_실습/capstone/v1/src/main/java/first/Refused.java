package first;

/** 거절. code는 까닭, retry는 이용자의 앱이 안전하게 할 수 있는 일이에요. */
public class Refused extends RuntimeException {
    public enum Retry { SAME_REQUEST_OK, CHECK_STATUS, DO_NOT_RETRY }
    public final int status; public final String code; public final Retry retry;

    public Refused(int status, String code, Retry retry, String words) {
        super(words); this.status = status; this.code = code; this.retry = retry;
    }
}
