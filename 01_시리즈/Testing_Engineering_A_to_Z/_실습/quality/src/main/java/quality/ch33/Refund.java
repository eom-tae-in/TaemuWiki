package quality.ch33;

/** 환불 금액을 정해요. 멤버는 전액, 아니면 절반이고, 이미 환불했으면 거절해요. */
public class Refund {
    // #region refund
    public static long amount(long paid, boolean member, boolean refunded) {
        if (refunded) throw new IllegalStateException("이미 환불함");
        return member ? paid : paid / 2;
    }
    // #endregion

    // #region receipt
    public static String receipt(long paid, Printer printer) {
        String text = "환불 " + paid + "원";
        printer.print(text);                    // 여기서 예외가 나면
        return text;                            // 이 줄은 돌지 않아요
    }
    // #endregion
    public interface Printer { void print(String text); }
}
