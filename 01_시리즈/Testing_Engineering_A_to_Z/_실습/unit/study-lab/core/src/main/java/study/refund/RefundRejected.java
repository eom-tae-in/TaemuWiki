package study.refund;

/** 왜 거절했는지를 글이 아니라 값으로 들고 있어요. */
public class RefundRejected extends RuntimeException {
    public final String code, rentalId;

    public RefundRejected(String code, String rentalId, long charged, long asked) {
        super("%s: %s 대여는 %d원을 받았는데 %d원을 요청했어요".formatted(code, rentalId, charged, asked));
        this.code = code;
        this.rentalId = rentalId;
    }
}
