package cafe.settlement;

import cafe.common.NotFoundException;
import java.time.LocalDate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SettlementService {
    private final JdbcClient jdbc;

    public SettlementService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @PreAuthorize("hasRole('OWNER')")
    public SettlementView of(LocalDate date) {
        return jdbc.sql("select sales_date, orders, amount, fee from daily_settlement where sales_date = ?").param(date)
                .query(SettlementView.class).optional()
                .orElseThrow(() -> new NotFoundException("아직 정산하지 않은 날: " + date));
    }
}
