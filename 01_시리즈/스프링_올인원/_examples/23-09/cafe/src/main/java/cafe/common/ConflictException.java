package cafe.common;

/** 지금 상태와 부딪쳐서 할 수 없을 때. */
public class ConflictException extends IllegalStateException {
    public ConflictException(String message) {
        super(message);
    }
}
