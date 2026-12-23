package cafe.settlement;

/** 주문 하나의 정산. 카드 수수료는 주문마다 1원 아래를 버려요. 그래서 합계에 한 번 곱하면 틀려요. */
public record SettlementLine(long orderId, int amount, int fee) {
    private static final int FEE_PER_THOUSAND = 25;                       // 2.5%

    static SettlementLine of(Sale sale) {
        return new SettlementLine(sale.orderId(), sale.amount(), sale.amount() * FEE_PER_THOUSAND / 1_000);
    }

    public record Sale(long orderId, int amount) {
    }
}
