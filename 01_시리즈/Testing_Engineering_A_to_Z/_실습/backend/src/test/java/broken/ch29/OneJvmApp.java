package broken.ch29;

import bike.approval.*;
import broken.ch28.UncheckedDesk;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 승인 창구만 결함으로 바꾼 앱이에요. */
@Import(bike.BikeApplication.class)
public class OneJvmApp {
    @Bean @Primary ApprovalDesk oneJvm(ApprovalAttempt attempt, AttemptLog log, BikeRepository bikes, JdbcClient jdbc, PlatformTransactionManager tx) {
        return new OneJvmDesk(attempt, log, new UncheckedDesk(bikes, jdbc), new TransactionTemplate(tx));
    }
    public static void main(String[] args) { SpringApplication.run(OneJvmApp.class, args); }
}
