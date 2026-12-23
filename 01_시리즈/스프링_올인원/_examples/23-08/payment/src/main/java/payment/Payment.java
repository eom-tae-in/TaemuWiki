package payment;

/** 결제 한 건. 바라는 상태(wanted)와 지금 상태(status)를 따로 적어요. */
record Payment(long orderId, long memberId, int amount, Wanted wanted, Status status, String reason, int attempts,
               String traceparent) {
    enum Wanted { PAY, CANCEL }

    enum Status { REQUESTED, APPROVED, DECLINED, CANCELED }
}
