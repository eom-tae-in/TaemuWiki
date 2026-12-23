package cafe.settlement;

import java.time.LocalDate;

public record SettlementView(LocalDate salesDate, int orders, long amount, long fee) {
}
