package broken.ch37;

import bike.approval.*;
import broken.ch28.UncheckedDesk;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 승인 창구만 "읽은 뒤 확인하지 않는" 결함으로 바꾼 앱이에요. */
@Import(bike.BikeApplication.class)
public class UncheckedApp {
    @Bean @Primary ApprovalDesk unchecked(ApprovalAttempt attempt, AttemptLog log, BikeRepository bikes, JdbcClient jdbc, PlatformTransactionManager tx) {
        var desk = new UncheckedDesk(bikes, jdbc); var each = new TransactionTemplate(tx);
        return new ApprovalDesk(attempt, log) {
            @Override public Approval approve(ApproveCommand c) { return each.execute(s -> desk.approve(c)); }
        };
    }
    public static void main(String[] args) { SpringApplication.run(UncheckedApp.class, args); }
}
