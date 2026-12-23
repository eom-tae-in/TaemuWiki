package cafe.common;

/** 찾는 것이 없을 때. 1단계의 약속(IllegalArgumentException)을 지키면서 뜻을 더 좁혔어요. */
public class NotFoundException extends IllegalArgumentException {
    public NotFoundException(String message) {
        super(message);
    }
}
