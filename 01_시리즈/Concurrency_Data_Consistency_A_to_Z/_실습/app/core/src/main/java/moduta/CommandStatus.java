package moduta;

/** 명령의 결과 조회. NOT_FOUND는 "안 됐다"가 아니라 "아직 확정된 것이 없다"예요. */
public record CommandStatus(State status, Approved approval, String reason) {
    public enum State { NOT_FOUND, PROCESSING, SUCCEEDED, REFUSED }
}
